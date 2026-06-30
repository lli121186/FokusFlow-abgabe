package ch.fokusflow.auth;

import ch.fokusflow.auth.model.Session;
import ch.fokusflow.auth.model.UserEntity;
import ch.fokusflow.auth.model.UserRole;
import ch.fokusflow.auth.repository.SessionRepository;
import ch.fokusflow.auth.service.AuthApplicationService;
import ch.fokusflow.auth.service.JwtService;
import ch.fokusflow.auth.service.LoginRateLimiter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;

import java.nio.charset.StandardCharsets;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

@RestController
@RequestMapping("/auth")
public class AuthController {
    private final JwtService jwtService;
    private final AuthApplicationService authService;
    private final PasswordEncoder passwordEncoder;
    private final SessionRepository sessionRepository;
    private final LoginRateLimiter loginRateLimiter;
    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(AuthController.class);

    public AuthController(JwtService jwtService, AuthApplicationService authService, PasswordEncoder passwordEncoder, SessionRepository sessionRepository, LoginRateLimiter loginRateLimiter) {
        this.jwtService = jwtService;
        this.authService = authService;
        this.passwordEncoder = passwordEncoder;
        this.sessionRepository = sessionRepository;
        this.loginRateLimiter = loginRateLimiter;
    }

    // -------------------------------------------------------------------------
    // Helper: SHA-256 hex digest
    // -------------------------------------------------------------------------
    private String sha256(String input) {
        try {
            var digest = java.security.MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(input.getBytes(StandardCharsets.UTF_8));
            var sb = new StringBuilder();
            for (byte b : hash) sb.append(String.format("%02x", b));
            return sb.toString();
        } catch (Exception e) {
            throw new RuntimeException("SHA-256 failed", e);
        }
    }

    // -------------------------------------------------------------------------
    // POST /auth/login
    // -------------------------------------------------------------------------
    @PostMapping(path = "/login", consumes = {
            org.springframework.http.MediaType.APPLICATION_JSON_VALUE,
            org.springframework.http.MediaType.APPLICATION_FORM_URLENCODED_VALUE,
            org.springframework.http.MediaType.ALL_VALUE
    })
    public ResponseEntity<?> login(
            @RequestBody(required = false) Map<String, String> body,
            HttpServletRequest request,
            HttpServletResponse response,
            @RequestParam(value = "email",    required = false) String emailParam,
            @RequestParam(value = "username", required = false) String usernameParam,
            @RequestParam(value = "password", required = false) String passwordParam) {
        try {
            String clientKey = clientKey(request);
            if (loginRateLimiter.isBlocked(clientKey)) {
                return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                        .body(Map.of("message", "Too many login attempts"));
            }

            String emailOrUsername;
            String password;

            if (body != null && !body.isEmpty()) {
                emailOrUsername = body.getOrDefault("email", body.getOrDefault("username", "")).trim();
                password = body.getOrDefault("password", "");
            } else {
                emailOrUsername = Optional.ofNullable(emailParam)
                        .orElse(Optional.ofNullable(usernameParam).orElse(""));
                emailOrUsername = emailOrUsername.trim();
                password = Optional.ofNullable(passwordParam).orElse("");
            }

            if (emailOrUsername.isEmpty()) {
                log.warn("Login request missing email/username. body={}, emailParam={}, usernameParam={}", body, emailParam, usernameParam);
                loginRateLimiter.recordAttempt(clientKey);
                return ResponseEntity.badRequest().body(Map.of("message", "Missing email/username"));
            }

            Optional<UserEntity> userOpt = authService.findByEmail(emailOrUsername);
            if (userOpt.isEmpty()) {
                log.info("Login failed: user not found for {}", emailOrUsername);
                loginRateLimiter.recordAttempt(clientKey);
                return ResponseEntity.status(401).body(Map.of("message", "Invalid credentials"));
            }
            UserEntity user = userOpt.get();
            if (!passwordEncoder.matches(password, user.getPasswordHash())) {
                log.info("Login failed: bad password for {}", emailOrUsername);
                loginRateLimiter.recordAttempt(clientKey);
                return ResponseEntity.status(401).body(Map.of("message", "Invalid credentials"));
            }

            String role = user.getRoles().isEmpty()
                    ? UserRole.USER.name()
                    : user.getRoles().iterator().next().getRole().name();

            // --- Create session ---
            Session session = new Session();
            session.setUserId(user.getId());
            session.setExpiresAt(OffsetDateTime.now().plusDays(30));
            String userAgent = request.getHeader("User-Agent");
            if (userAgent != null) session.setUserAgent(userAgent);
            session = sessionRepository.save(session);

            // Generate refresh token and store its hash
            String refreshToken = java.util.Base64.getUrlEncoder().withoutPadding()
                    .encodeToString(java.security.SecureRandom.getInstanceStrong().generateSeed(32));
            session.setRefreshTokenHash(sha256(refreshToken));
            sessionRepository.save(session);
            loginRateLimiter.reset(clientKey);

            String token = jwtService.generateToken(
                    user.getId().toString(), user.getEmail(), role, session.getId().toString());

            ResponseCookie cookie = ResponseCookie.from("access_token", Objects.requireNonNull(token))
                    .httpOnly(true)
                    .secure(true)
                    .sameSite("Strict")
                    .path("/")
                    .maxAge(jwtService.getTokenTtlSeconds())
                    .build();
            response.addHeader(HttpHeaders.SET_COOKIE, cookie.toString());

            return ResponseEntity.ok(Map.of(
                    "accessToken",  token,
                    "tokenType",    "Bearer",
                    "expiresIn",    jwtService.getTokenTtlSeconds(),
                    "userId",       user.getId().toString(),
                    "refreshToken", refreshToken
            ));
        } catch (Exception e) {
            log.error("Login processing error", e);
            return ResponseEntity.status(500).body(Map.of("message", "Login error"));
        }
    }

    private String clientKey(HttpServletRequest request) {
        String forwardedFor = request.getHeader("X-Forwarded-For");
        if (forwardedFor != null && !forwardedFor.isBlank()) {
            return forwardedFor.split(",")[0].trim();
        }
        String remoteAddr = request.getRemoteAddr();
        return remoteAddr != null ? remoteAddr : "unknown";
    }

    // -------------------------------------------------------------------------
    // POST /auth/logout
    // -------------------------------------------------------------------------
    @PostMapping("/logout")
    public ResponseEntity<?> logout(Authentication auth, HttpServletResponse response) {
        if (auth != null) {
            // Clear the access-token cookie
            ResponseCookie cookie = ResponseCookie.from("access_token", "")
                    .httpOnly(true)
                    .secure(true)
                    .sameSite("Strict")
                    .path("/")
                    .maxAge(0)
                    .build();
            response.addHeader(HttpHeaders.SET_COOKIE, cookie.toString());
        }
        return ResponseEntity.ok(Map.of("message", "Logged out"));
    }

    // -------------------------------------------------------------------------
    // POST /auth/refresh
    // -------------------------------------------------------------------------
    @PostMapping("/refresh")
    public ResponseEntity<?> refresh(
            @RequestBody Map<String, String> body,
            HttpServletResponse httpResponse) {
        String refreshToken = body.getOrDefault("refreshToken", "");
        if (refreshToken.isBlank()) {
            return ResponseEntity.badRequest().body(Map.of("message", "refreshToken required"));
        }

        String hash = sha256(refreshToken);
        Optional<Session> sessionOpt = sessionRepository.findByRefreshTokenHash(hash);
        if (sessionOpt.isEmpty() || !sessionOpt.get().isValid()) {
            return ResponseEntity.status(401).body(Map.of("message", "Invalid or expired refresh token"));
        }

        Session session = sessionOpt.get();
        session.setLastSeenAt(OffsetDateTime.now());
        sessionRepository.save(session);

        Optional<UserEntity> userOpt = authService.findById(session.getUserId());
        if (userOpt.isEmpty()) return ResponseEntity.status(401).build();
        UserEntity user = userOpt.get();

        String role = user.getRoles().isEmpty()
                ? UserRole.USER.name()
                : user.getRoles().iterator().next().getRole().name();

        String token = jwtService.generateToken(
                user.getId().toString(), user.getEmail(), role, session.getId().toString());

        ResponseCookie cookie = ResponseCookie.from("access_token", Objects.requireNonNull(token))
                .httpOnly(true)
                .secure(true)
                .sameSite("Strict")
                .path("/")
                .maxAge(jwtService.getTokenTtlSeconds())
                .build();
        httpResponse.addHeader(HttpHeaders.SET_COOKIE, cookie.toString());

        return ResponseEntity.ok(Map.of(
                "accessToken", token,
                "tokenType",   "Bearer",
                "expiresIn",   jwtService.getTokenTtlSeconds()
        ));
    }

    // -------------------------------------------------------------------------
    // GET /auth/sessions
    // -------------------------------------------------------------------------
    @GetMapping("/sessions")
    public ResponseEntity<?> getSessions(Authentication auth) {
        if (auth == null) return ResponseEntity.status(401).build();
        UUID userId = UUID.fromString(auth.getName());
        List<Session> sessions = sessionRepository.findByUserIdAndRevokedAtIsNull(userId);
        return ResponseEntity.ok(sessions.stream().map(s -> Map.of(
                "id",          s.getId().toString(),
                "deviceLabel", s.getDeviceLabel() != null ? s.getDeviceLabel() : "",
                "createdAt",   s.getCreatedAt().toString(),
                "lastSeenAt",  s.getLastSeenAt().toString()
        )).toList());
    }

    // -------------------------------------------------------------------------
    // GET /auth/me
    // -------------------------------------------------------------------------
    @GetMapping("/me")
    public ResponseEntity<?> me(Authentication auth) {
        if (auth == null) return ResponseEntity.status(401).build();
        UUID userId = UUID.fromString(auth.getName());
        Optional<UserEntity> userOpt = authService.findById(userId);
        if (userOpt.isEmpty()) return ResponseEntity.status(404).build();
        UserEntity user = userOpt.get();
        Map<String, Object> resp = new java.util.HashMap<>();
        resp.put("id", user.getId().toString());
        resp.put("email", user.getEmail());
        if (user.getPhoneNumber() != null) resp.put("phoneNumber", user.getPhoneNumber());
        String role = user.getRoles().isEmpty()
                ? "USER"
                : user.getRoles().iterator().next().getRole().name();
        resp.put("role", role);
        return ResponseEntity.ok(resp);
    }

    // -------------------------------------------------------------------------
    // DELETE /auth/sessions/{sessionId}
    // -------------------------------------------------------------------------
    @DeleteMapping("/sessions/{sessionId}")
    public ResponseEntity<?> revokeSession(
            @PathVariable UUID sessionId,
            Authentication auth) {
        if (auth == null) return ResponseEntity.status(401).build();
        if (sessionId == null) return ResponseEntity.badRequest().build();
        UUID userId = UUID.fromString(auth.getName());
        Optional<Session> sessionOpt = sessionRepository.findById(sessionId);
        if (sessionOpt.isEmpty() || !sessionOpt.get().getUserId().equals(userId)) {
            return ResponseEntity.status(404).build();
        }
        Session session = sessionOpt.get();
        session.setRevokedAt(OffsetDateTime.now());
        sessionRepository.save(session);
        return ResponseEntity.noContent().build();
    }

    // -------------------------------------------------------------------------
    // POST /auth/register
    // -------------------------------------------------------------------------
    @PostMapping("/register")
    public ResponseEntity<?> register(@RequestBody Map<String, String> body) {
        try {
            String username = body.getOrDefault("username", "");
            String email    = body.getOrDefault("email",    "");
            String password = body.getOrDefault("password", "");
            Map<String, Object> result = authService.register(username, email, password);
            return ResponseEntity.status(201).body(result);
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("message", e.getMessage()));
        } catch (IllegalStateException e) {
            return ResponseEntity.status(409).body(Map.of("message", e.getMessage()));
        }
    }

    // -------------------------------------------------------------------------
    // GET /auth/users/{userId}
    // -------------------------------------------------------------------------
    @GetMapping("/users/{userId}")
    public ResponseEntity<?> getUserById(@PathVariable String userId, Authentication auth) {
        if (auth == null) return ResponseEntity.status(401).body(Map.of("message", "Unauthorized"));
        try {
            UUID requestedId = UUID.fromString(userId);
            UUID authenticatedId = UUID.fromString(auth.getName());
            // Only allow users to fetch their own data (or allow internal service calls)
            if (!authenticatedId.equals(requestedId)) {
                return ResponseEntity.status(403).body(Map.of("message", "Access denied"));
            }
            Optional<UserEntity> userOpt = authService.findById(requestedId);
            if (userOpt.isEmpty()) {
                return ResponseEntity.status(404).body(Map.of("message", "User not found"));
            }
            UserEntity user = userOpt.get();
            Map<String, Object> resp = new java.util.HashMap<>();
            resp.put("id", user.getId().toString());
            resp.put("email", user.getEmail());
            if (user.getPhoneNumber() != null) resp.put("phoneNumber", user.getPhoneNumber());
            return ResponseEntity.ok(resp);
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("message", "Invalid user ID format"));
        }
    }

    // -------------------------------------------------------------------------
    // POST /auth/change-password
    // -------------------------------------------------------------------------
    @PostMapping("/change-password")
    public ResponseEntity<?> changePassword(
            @RequestBody Map<String, String> body,
            Authentication auth) {
        if (auth == null || auth.getName() == null) {
            return ResponseEntity.status(401).body(Map.of("message", "Unauthorized"));
        }
        String authName = auth.getName();
        try {
            String currentPassword = body.getOrDefault("currentPassword", "");
            String newPassword     = body.getOrDefault("newPassword",     "");

            UUID userId = UUID.fromString(authName);
            Optional<UserEntity> userOpt = authService.findById(userId);
            if (userOpt.isEmpty()) {
                return ResponseEntity.status(404).body(Map.of("message", "User not found"));
            }

            UserEntity user = userOpt.get();
            if (!passwordEncoder.matches(currentPassword, user.getPasswordHash())) {
                return ResponseEntity.status(401).body(Map.of("message", "Current password is incorrect"));
            }
            if (newPassword.length() < 10) {
                return ResponseEntity.badRequest().body(Map.of("message", "New password must be at least 10 characters"));
            }

            user.setPasswordHash(passwordEncoder.encode(newPassword));
            authService.saveUser(user);

            return ResponseEntity.ok(Map.of("message", "Password changed successfully"));
        } catch (Exception e) {
            log.error("Password change failed for user {}", authName, e);
            return ResponseEntity.status(500).body(Map.of("code", "PASSWORD_CHANGE_FAILED", "message", "Das Passwort konnte nicht geändert werden."));
        }
    }
}

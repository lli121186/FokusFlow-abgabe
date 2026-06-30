package ch.fokusflow.auth.security;

import ch.fokusflow.auth.AuthController;
import ch.fokusflow.auth.SecurityConfig;
import ch.fokusflow.auth.model.UserEntity;
import ch.fokusflow.auth.service.AuthApplicationService;
import ch.fokusflow.auth.model.Session;
import ch.fokusflow.auth.repository.SessionRepository;
import ch.fokusflow.auth.service.JwtService;
import ch.fokusflow.auth.service.LoginRateLimiter;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.context.annotation.Import;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(AuthController.class)
@Import({SecurityConfig.class, JwtService.class})
class JwtTokenTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private AuthApplicationService authService;

    @MockitoBean
    private PasswordEncoder passwordEncoder;

    @MockitoBean
    private SessionRepository sessionRepository;

    @MockitoBean
    private LoginRateLimiter loginRateLimiter;

    // Muss mit dem Default in AuthController übereinstimmen
    private static final String JWT_SECRET = "dev-secret-change-me-dev-secret-change-me";

    @BeforeEach
    void setUp() {
        when(loginRateLimiter.isBlocked(anyString())).thenReturn(false);
        when(sessionRepository.save(any(Session.class))).thenAnswer(invocation -> {
            Session session = invocation.getArgument(0);
            if (session.getId() == null) {
                session.setId(UUID.randomUUID());
            }
            return session;
        });
    }

    @Test
    void login_shouldReturnTokenWithCorrectEmailAndRoleClaim() throws Exception {
        UserEntity user = buildUser("user@example.com");
        when(authService.findByEmail("user@example.com")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("password123", user.getPasswordHash())).thenReturn(true);

        MvcResult result = mockMvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"user@example.com\",\"password\":\"password123\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").exists())
                .andReturn();

        Claims claims = parseToken(extractToken(result));

        assertThat(claims.getSubject()).isNotBlank(); // subject is the userId UUID
        assertThat(claims.get("email")).isEqualTo("user@example.com");
        assertThat(claims.get("role")).isEqualTo("USER");
    }

    @Test
    void login_shouldReturnTokenThatExpiresIn3600Seconds() throws Exception {
        UserEntity user = buildUser("user@example.com");
        when(authService.findByEmail("user@example.com")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("password123", user.getPasswordHash())).thenReturn(true);

        MvcResult result = mockMvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"user@example.com\",\"password\":\"password123\"}"))
                .andExpect(status().isOk())
                .andReturn();

        Claims claims = parseToken(extractToken(result));

        long ttlSeconds = (claims.getExpiration().getTime() - claims.getIssuedAt().getTime()) / 1000;
        assertThat(ttlSeconds).isEqualTo(3600);
    }

    @Test
    void tamperedToken_shouldFailValidation() {
        // Payload is manually modified but signature remains from original
        String tampered = "eyJhbGciOiJIUzI1NiJ9.eyJzdWIiOiJoYWNrZXJAZXZpbC5jb20ifQ.INVALIDSIGNATURE";

        SecretKey key = Keys.hmacShaKeyFor(JWT_SECRET.getBytes(StandardCharsets.UTF_8));

        assertThatThrownBy(() ->
                Jwts.parserBuilder().setSigningKey(key).build().parseClaimsJws(tampered)
        ).isInstanceOf(Exception.class);
    }

    @Test
    void tokenSignedWithWrongSecret_shouldFailValidation() {
        SecretKey wrongKey = Keys.hmacShaKeyFor(
                "wrong-secret-key-wrong-secret-key-wrong!!".getBytes(StandardCharsets.UTF_8)
        );
        String fakeToken = Jwts.builder()
                .setSubject("hacker@evil.com")
                .claim("role", "ADMIN")
                .signWith(wrongKey)
                .compact();

        SecretKey correctKey = Keys.hmacShaKeyFor(JWT_SECRET.getBytes(StandardCharsets.UTF_8));

        assertThatThrownBy(() ->
                Jwts.parserBuilder().setSigningKey(correctKey).build().parseClaimsJws(fakeToken)
        ).isInstanceOf(Exception.class);
    }

    // ── Helpers ──────────────────────────────────────────────────────────────

    private UserEntity buildUser(String email) {
        UserEntity user = new UserEntity();
        user.setId(UUID.randomUUID());
        user.setEmail(email);
        user.setPasswordHash("$2a$10$hashed");
        return user;
    }

    private String extractToken(MvcResult result) throws Exception {
        String body = result.getResponse().getContentAsString();
        return objectMapper.readValue(body, Map.class).get("accessToken").toString();
    }

    private Claims parseToken(String token) {
        SecretKey key = Keys.hmacShaKeyFor(JWT_SECRET.getBytes(StandardCharsets.UTF_8));
        return Jwts.parserBuilder().setSigningKey(key).build().parseClaimsJws(token).getBody();
    }
}

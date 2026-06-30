package ch.fokusflow.auth.security;

import ch.fokusflow.auth.AuthController;
import ch.fokusflow.auth.SecurityConfig;
import ch.fokusflow.auth.service.AuthApplicationService;
import ch.fokusflow.auth.service.JwtService;
import ch.fokusflow.auth.repository.SessionRepository;
import ch.fokusflow.auth.service.LoginRateLimiter;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Optional;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(AuthController.class)
@Import(SecurityConfig.class)
class SecurityConfigTest {

    private static final String TEST_USER_ID = "aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa";
    private static final String JWT_SECRET = "dev-secret-change-me-dev-secret-change-me";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private AuthApplicationService authService;

    @MockitoBean
    private PasswordEncoder passwordEncoder;

    @MockitoBean
    private JwtService jwtService;

    @MockitoBean
    private SessionRepository sessionRepository;

    @MockitoBean
    private LoginRateLimiter loginRateLimiter;

    @Test
    void changePasswordEndpoint_shouldRequireAuthentication() throws Exception {
        mockMvc.perform(post("/auth/change-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"currentPassword\":\"old\",\"newPassword\":\"newPass123\"}"))
                .andExpect(status().is4xxClientError());
    }

    @Test
    void meEndpoint_withValidJwt_shouldReachController() throws Exception {
        UUID userId = UUID.fromString(TEST_USER_ID);
        var user = new ch.fokusflow.auth.model.UserEntity();
        user.setId(userId);
        user.setEmail("jwt-user@example.com");
        when(authService.findById(userId)).thenReturn(Optional.of(user));

        mockMvc.perform(get("/auth/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + buildToken(TEST_USER_ID, "USER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(TEST_USER_ID))
                .andExpect(jsonPath("$.email").value("jwt-user@example.com"));
    }

    @Test
    void meEndpoint_withInvalidJwt_shouldRemainUnauthorized() throws Exception {
        mockMvc.perform(get("/auth/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer not.a.valid.jwt"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void sessionsEndpoint_withValidJwt_shouldUseAuthenticatedSubject() throws Exception {
        UUID userId = UUID.fromString(TEST_USER_ID);
        when(sessionRepository.findByUserIdAndRevokedAtIsNull(userId)).thenReturn(java.util.List.of());

        mockMvc.perform(get("/auth/sessions")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + buildToken(TEST_USER_ID, "USER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray());
    }

    @Test
    void changePasswordEndpoint_withValidJwt_shouldReachController() throws Exception {
        UUID userId = UUID.fromString(TEST_USER_ID);
        var user = new ch.fokusflow.auth.model.UserEntity();
        user.setId(userId);
        user.setEmail("jwt-user@example.com");
        user.setPasswordHash("$2a$10$hashedPassword");
        when(authService.findById(userId)).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("Current123!", user.getPasswordHash())).thenReturn(true);
        when(passwordEncoder.encode("NewPassword123!")).thenReturn("$2a$10$newHash");
        when(authService.saveUser(any(ch.fokusflow.auth.model.UserEntity.class))).thenReturn(user);

        mockMvc.perform(post("/auth/change-password")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + buildToken(TEST_USER_ID, "USER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"currentPassword\":\"Current123!\",\"newPassword\":\"NewPassword123!\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Password changed successfully"));

        verify(authService).saveUser(any(ch.fokusflow.auth.model.UserEntity.class));
    }

    @Test
    void loginEndpoint_shouldBePubliclyAccessible_reachesController() throws Exception {
        when(authService.findByEmail(anyString())).thenReturn(Optional.empty());

        mockMvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"any@test.com\",\"password\":\"pass\"}"))
                .andExpect(jsonPath("$.message").exists());
    }

    @Test
    void registerEndpoint_shouldBePubliclyAccessible_reachesController() throws Exception {
        when(authService.register(anyString(), anyString(), anyString()))
                .thenThrow(new IllegalArgumentException("Email is required"));

        mockMvc.perform(post("/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"u\",\"email\":\"\",\"password\":\"\"}"))
                .andExpect(jsonPath("$.message").exists());
    }

    @Test
    void getUserByIdEndpoint_shouldBePubliclyAccessible_reachesController() throws Exception {
        UUID userId = UUID.fromString(TEST_USER_ID);
        when(authService.findById(userId)).thenReturn(Optional.empty());

        mockMvc.perform(get("/auth/users/" + userId)
                        .with(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user(TEST_USER_ID)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").exists());
    }

    private String buildToken(String subject, String role) {
        SecretKey key = Keys.hmacShaKeyFor(JWT_SECRET.getBytes(StandardCharsets.UTF_8));
        return Jwts.builder()
                .setSubject(subject)
                .claim("role", role)
                .signWith(key)
                .compact();
    }
}

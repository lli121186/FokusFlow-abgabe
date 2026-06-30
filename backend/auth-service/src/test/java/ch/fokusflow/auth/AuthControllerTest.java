package ch.fokusflow.auth;

import ch.fokusflow.auth.SecurityConfig;
import ch.fokusflow.auth.model.UserEntity;
import ch.fokusflow.auth.model.Session;
import ch.fokusflow.auth.service.AuthApplicationService;
import ch.fokusflow.auth.service.JwtService;
import ch.fokusflow.auth.repository.SessionRepository;
import ch.fokusflow.auth.service.LoginRateLimiter;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(AuthController.class)
@Import(SecurityConfig.class)
class AuthControllerTest {

        private static final String TEST_USER_ID = "aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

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

    private UserEntity testUser;

    @BeforeEach
    void setUp() {
        testUser = new UserEntity();
                testUser.setId(UUID.fromString(TEST_USER_ID));
        testUser.setEmail("test@example.com");
        testUser.setPasswordHash("$2a$10$hashedPassword");
                when(loginRateLimiter.isBlocked(anyString())).thenReturn(false);
                when(jwtService.generateToken(anyString(), anyString(), anyString(), anyString())).thenReturn("test-jwt-token");
                when(jwtService.getTokenTtlSeconds()).thenReturn(3600);
                when(sessionRepository.save(any(Session.class))).thenAnswer(invocation -> {
                        Session session = invocation.getArgument(0);
                        if (session.getId() == null) {
                                session.setId(UUID.randomUUID());
                        }
                        return session;
                });
    }

    @Test
    void login_shouldReturnToken_whenCredentialsAreValid() throws Exception {
        // Given
        Map<String, String> loginRequest = Map.of(
                "email", "test@example.com",
                "password", "correctPassword"
        );

        when(authService.findByEmail("test@example.com")).thenReturn(Optional.of(testUser));
        when(passwordEncoder.matches("correctPassword", testUser.getPasswordHash())).thenReturn(true);

        // When & Then
        mockMvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(loginRequest)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").exists())
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.expiresIn").value(3600))
                .andExpect(cookie().exists("access_token"));

        verify(authService, times(1)).findByEmail("test@example.com");
        verify(passwordEncoder, times(1)).matches("correctPassword", testUser.getPasswordHash());
    }

    @Test
    void login_shouldReturnBadRequest_whenEmailIsEmpty() throws Exception {
        // Given
        Map<String, String> loginRequest = Map.of(
                "email", "",
                "password", "password"
        );

        // When & Then
        mockMvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(loginRequest)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Missing email/username"));

        verify(authService, never()).findByEmail(anyString());
    }

    @Test
    void login_shouldReturnUnauthorized_whenUserNotFound() throws Exception {
        // Given
        Map<String, String> loginRequest = Map.of(
                "email", "nonexistent@example.com",
                "password", "password"
        );

        when(authService.findByEmail("nonexistent@example.com")).thenReturn(Optional.empty());

        // When & Then
        mockMvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(loginRequest)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Invalid credentials"));

        verify(authService, times(1)).findByEmail("nonexistent@example.com");
        verify(passwordEncoder, never()).matches(anyString(), anyString());
    }

    @Test
    void login_shouldReturnUnauthorized_whenPasswordIsIncorrect() throws Exception {
        // Given
        Map<String, String> loginRequest = Map.of(
                "email", "test@example.com",
                "password", "wrongPassword"
        );

        when(authService.findByEmail("test@example.com")).thenReturn(Optional.of(testUser));
        when(passwordEncoder.matches("wrongPassword", testUser.getPasswordHash())).thenReturn(false);

        // When & Then
        mockMvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(loginRequest)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Invalid credentials"));

        verify(authService, times(1)).findByEmail("test@example.com");
        verify(passwordEncoder, times(1)).matches("wrongPassword", testUser.getPasswordHash());
    }

    @Test
    void login_shouldAcceptUsernameField_forBackwardCompatibility() throws Exception {
        // Given
        Map<String, String> loginRequest = Map.of(
                "username", "test@example.com",
                "password", "correctPassword"
        );

        when(authService.findByEmail("test@example.com")).thenReturn(Optional.of(testUser));
        when(passwordEncoder.matches("correctPassword", testUser.getPasswordHash())).thenReturn(true);

        // When & Then
        mockMvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(loginRequest)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").exists());

        verify(authService, times(1)).findByEmail("test@example.com");
    }

    @Test
    void register_shouldCreateUser_withValidData() throws Exception {
        // Given
        Map<String, String> registerRequest = Map.of(
                "username", "newuser",
                "email", "newuser@example.com",
                "password", "securePassword123"
        );

        Map<String, Object> serviceResponse = Map.of(
                "message", "User registered successfully",
                "email", "newuser@example.com",
                "id", UUID.randomUUID()
        );

        when(authService.register("newuser", "newuser@example.com", "securePassword123"))
                .thenReturn(serviceResponse);

        // When & Then
        mockMvc.perform(post("/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(registerRequest)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.message").value("User registered successfully"))
                .andExpect(jsonPath("$.email").value("newuser@example.com"))
                .andExpect(jsonPath("$.id").exists());

        verify(authService, times(1)).register("newuser", "newuser@example.com", "securePassword123");
    }

    @Test
    void register_shouldReturnBadRequest_whenValidationFails() throws Exception {
        // Given
        Map<String, String> registerRequest = Map.of(
                "username", "user",
                "email", "",
                "password", "password"
        );

        when(authService.register(anyString(), anyString(), anyString()))
                .thenThrow(new IllegalArgumentException("Email is required"));

        // When & Then
        mockMvc.perform(post("/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(registerRequest)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Email is required"));
    }

    @Test
    void register_shouldReturnConflict_whenUserAlreadyExists() throws Exception {
        // Given
        Map<String, String> registerRequest = Map.of(
                "username", "existinguser",
                "email", "existing@example.com",
                "password", "password"
        );

        when(authService.register(anyString(), anyString(), anyString()))
                .thenThrow(new IllegalStateException("User with this email already exists"));

        // When & Then
        mockMvc.perform(post("/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(registerRequest)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("User with this email already exists"));
    }

    @Test
    void getUserById_shouldReturnUser_whenUserExists() throws Exception {
        // Given
        UUID userId = testUser.getId();
        when(authService.findById(userId)).thenReturn(Optional.of(testUser));

        // When & Then
        mockMvc.perform(get("/auth/users/" + userId)
                        .with(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user(TEST_USER_ID)))
                .andExpect(status().isOk());

        verify(authService, times(1)).findById(userId);
    }

    @Test
    void getUserById_shouldReturnNotFound_whenUserDoesNotExist() throws Exception {
        // Given
        UUID userId = testUser.getId();
        when(authService.findById(userId)).thenReturn(Optional.empty());

        // When & Then
        mockMvc.perform(get("/auth/users/" + userId)
                        .with(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user(TEST_USER_ID)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("User not found"));

        verify(authService, times(1)).findById(userId);
    }

    // ── change-password ───────────────────────────────────────────────────────

    @Test
        @org.springframework.security.test.context.support.WithMockUser(username = TEST_USER_ID)
    void changePassword_shouldSucceed_withCorrectCurrentPassword() throws Exception {
        // Given
                when(authService.findById(testUser.getId())).thenReturn(Optional.of(testUser));
        when(passwordEncoder.matches("currentPass123", testUser.getPasswordHash())).thenReturn(true);
        when(passwordEncoder.encode("newPassword123")).thenReturn("$2a$10$newHashedPassword");
        when(authService.saveUser(any(UserEntity.class))).thenReturn(testUser);

        Map<String, String> body = Map.of(
                "currentPassword", "currentPass123",
                "newPassword", "newPassword123"
        );

        // When & Then
        mockMvc.perform(post("/auth/change-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Password changed successfully"));

        verify(authService, times(1)).saveUser(any(UserEntity.class));
    }

    @Test
        @org.springframework.security.test.context.support.WithMockUser(username = TEST_USER_ID)
    void changePassword_shouldReturnUnauthorized_whenCurrentPasswordIsWrong() throws Exception {
        // Given
                when(authService.findById(testUser.getId())).thenReturn(Optional.of(testUser));
        when(passwordEncoder.matches("wrongPassword", testUser.getPasswordHash())).thenReturn(false);

        Map<String, String> body = Map.of(
                "currentPassword", "wrongPassword",
                "newPassword", "newPassword123"
        );

        // When & Then
        mockMvc.perform(post("/auth/change-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Current password is incorrect"));

        verify(authService, never()).saveUser(any());
    }

    @Test
        @org.springframework.security.test.context.support.WithMockUser(username = TEST_USER_ID)
    void changePassword_shouldReturnBadRequest_whenNewPasswordTooShort() throws Exception {
        // Given
                when(authService.findById(testUser.getId())).thenReturn(Optional.of(testUser));
        when(passwordEncoder.matches("currentPass123", testUser.getPasswordHash())).thenReturn(true);

        Map<String, String> body = Map.of(
                "currentPassword", "currentPass123",
                "newPassword", "abc"
        );

        // When & Then
        mockMvc.perform(post("/auth/change-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("New password must be at least 10 characters"));

        verify(authService, never()).saveUser(any());
    }
}

package ch.fokusflow.auth.integration;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import ch.fokusflow.auth.service.LoginRateLimiter;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
class AuthIntegrationTest {

    @Container
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:15")
            .withDatabaseName("fokusflow")
            .withUsername("fokusflow")
            .withPassword("f3r13n")
            .withInitScript("db/init-test.sql");

    @DynamicPropertySource
    static void configureProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);
        registry.add("spring.jpa.hibernate.ddl-auto", () -> "none");
        registry.add("spring.flyway.enabled", () -> "false");
        registry.add("JWT_SECRET", () -> "integration-test-secret-long-enough-for-hs256-algorithm");
    }

    @Autowired
    private MockMvc mockMvc;

    @Test
    void register_and_login_fullFlow() throws Exception {
        String email = "integration-test-" + System.currentTimeMillis() + "@example.com";
        String password = "TestPass123!";

        // Register
        mockMvc.perform(post("/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"username\":\"testuser\",\"password\":\"" + password + "\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.email").value(email));

        // Login with correct credentials
        mockMvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"" + password + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").exists())
                .andExpect(jsonPath("$.refreshToken").exists())
                .andExpect(jsonPath("$.userId").exists())
                .andExpect(jsonPath("$.expiresIn").value(3600));
    }

    @Test
    void login_withWrongPassword_returns401() throws Exception {
        String email = "wrong-pass-" + System.currentTimeMillis() + "@example.com";

        // Register first
        mockMvc.perform(post("/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"wrong-pass\",\"email\":\"" + email + "\",\"password\":\"RightPass123!\"}"))
                .andExpect(status().isCreated());

        // Login with wrong password
        mockMvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"WrongPass!\"}"))
                .andExpect(status().isUnauthorized());
    }

        @Test
        void login_shouldRateLimitRepeatedFailuresFromSameIp() throws Exception {
                String email = "rate-limit-" + System.currentTimeMillis() + "@example.com";

                mockMvc.perform(post("/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"rate-limit\",\"email\":\"" + email + "\",\"password\":\"RightPass123!\"}"))
                                .andExpect(status().isCreated());

                RequestPostProcessor sameIp = request -> {
                        request.setRemoteAddr("10.77.77.77");
                        return request;
                };

                for (int attempt = 0; attempt < LoginRateLimiter.MAX_ATTEMPTS; attempt++) {
                        mockMvc.perform(post("/auth/login")
                                                        .with(sameIp)
                                                        .contentType(MediaType.APPLICATION_JSON)
                                                        .content("{\"email\":\"" + email + "\",\"password\":\"WrongPass!\"}"))
                                        .andExpect(status().isUnauthorized());
                }

                mockMvc.perform(post("/auth/login")
                                                .with(sameIp)
                                                .contentType(MediaType.APPLICATION_JSON)
                                                .content("{\"email\":\"" + email + "\",\"password\":\"WrongPass!\"}"))
                                .andExpect(status().isTooManyRequests())
                                .andExpect(jsonPath("$.message").value("Too many login attempts"));
        }

    @Test
    void register_duplicateEmail_returns409() throws Exception {
        String email = "dup-" + System.currentTimeMillis() + "@example.com";

        mockMvc.perform(post("/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"dup-user\",\"email\":\"" + email + "\",\"password\":\"Password123!\"}"))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"dup-user\",\"email\":\"" + email + "\",\"password\":\"Password123!\"}"))
                .andExpect(status().isConflict());
    }

    @Test
    void refresh_withValidRefreshToken_returnsNewAccessToken() throws Exception {
        String email = "refresh-" + System.currentTimeMillis() + "@example.com";

        mockMvc.perform(post("/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"refresh-user\",\"email\":\"" + email + "\",\"password\":\"Password123!\"}"))
                .andExpect(status().isCreated());

        // Login to get refresh token
        var loginResult = mockMvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"Password123!\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.refreshToken").exists())
                .andReturn();

        String responseBody = loginResult.getResponse().getContentAsString();
        com.fasterxml.jackson.databind.ObjectMapper mapper = new com.fasterxml.jackson.databind.ObjectMapper();
        String refreshToken = mapper.readTree(responseBody).get("refreshToken").asText();

        // Use refresh token to get a new access token
        mockMvc.perform(post("/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"refreshToken\":\"" + refreshToken + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").exists());
    }

    // ── /auth/me Integration Tests ─────────────────────────────────────────────

    @Test
    void me_withValidJwt_returnsUserProfile() throws Exception {
        String email = "me-" + System.currentTimeMillis() + "@example.com";

        mockMvc.perform(post("/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"me-user\",\"email\":\"" + email + "\",\"password\":\"Password123!\"}"))
                .andExpect(status().isCreated());

        var loginResult = mockMvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"Password123!\"}"))
                .andExpect(status().isOk())
                .andReturn();

        String token = new com.fasterxml.jackson.databind.ObjectMapper()
                .readTree(loginResult.getResponse().getContentAsString())
                .get("accessToken").asText();

        mockMvc.perform(get("/auth/me")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value(email))
                .andExpect(jsonPath("$.id").exists())
                .andExpect(jsonPath("$.role").exists());
    }

    @Test
    void me_withoutJwt_returns401() throws Exception {
        mockMvc.perform(get("/auth/me"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void me_withInvalidJwt_returns401() throws Exception {
        mockMvc.perform(get("/auth/me")
                        .header("Authorization", "Bearer this.is.not.a.valid.jwt"))
                .andExpect(status().isUnauthorized());
    }

    // ── /auth/sessions Integration Tests ──────────────────────────────────────

    @Test
    void sessions_withValidJwt_returnsSessionList() throws Exception {
        String email = "sessions-" + System.currentTimeMillis() + "@example.com";

        mockMvc.perform(post("/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"sessions-user\",\"email\":\"" + email + "\",\"password\":\"Password123!\"}"))
                .andExpect(status().isCreated());

        var loginResult = mockMvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"Password123!\"}"))
                .andExpect(status().isOk())
                .andReturn();

        String token = new com.fasterxml.jackson.databind.ObjectMapper()
                .readTree(loginResult.getResponse().getContentAsString())
                .get("accessToken").asText();

        mockMvc.perform(get("/auth/sessions")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray())
                .andExpect(jsonPath("$[0].id").exists());
    }

    @Test
    void sessions_withoutJwt_returns401() throws Exception {
        mockMvc.perform(get("/auth/sessions"))
                .andExpect(status().isUnauthorized());
    }

    // ── /auth/change-password Integration Tests ────────────────────────────────

    @Test
    void changePassword_withValidJwt_succeeds() throws Exception {
        String email = "chgpw-" + System.currentTimeMillis() + "@example.com";
        String oldPassword = "OldPass123!";
        String newPassword = "NewPass456!XY";

        mockMvc.perform(post("/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"chgpw-user\",\"email\":\"" + email + "\",\"password\":\"" + oldPassword + "\"}"))
                .andExpect(status().isCreated());

        var loginResult = mockMvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"" + oldPassword + "\"}"))
                .andExpect(status().isOk())
                .andReturn();

        String token = new com.fasterxml.jackson.databind.ObjectMapper()
                .readTree(loginResult.getResponse().getContentAsString())
                .get("accessToken").asText();

        mockMvc.perform(post("/auth/change-password")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"currentPassword\":\"" + oldPassword + "\",\"newPassword\":\"" + newPassword + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Password changed successfully"));

        // Old password no longer valid
        mockMvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"" + oldPassword + "\"}"))
                .andExpect(status().isUnauthorized());

        // New password works
        mockMvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"" + newPassword + "\"}"))
                .andExpect(status().isOk());
    }

    @Test
    void changePassword_withoutJwt_returns401() throws Exception {
        mockMvc.perform(post("/auth/change-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"currentPassword\":\"old\",\"newPassword\":\"newPassXYZ123\"}"))
                .andExpect(status().isUnauthorized());
    }
}

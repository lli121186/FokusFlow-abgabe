package ch.fokusflow.notification.web;

import ch.fokusflow.notification.domain.Notification;
import ch.fokusflow.notification.domain.NotificationRepository;
import ch.fokusflow.notification.config.SecurityConfig;
import ch.fokusflow.notification.service.EmailService;
import ch.fokusflow.notification.service.FcmService;
import ch.fokusflow.notification.service.SmsService;
import ch.fokusflow.notification.web.dto.FcmTokenRequest;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.*;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(NotificationController.class)
@Import(SecurityConfig.class)
@TestPropertySource(properties = {
    "fokusflow.mail.test-recipient=test@example.com",
    "fokusflow.sms.test-number=+41000000000",
    "fokusflow.notifications.test-endpoints-enabled=true"
})
class NotificationControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private EmailService emailService;

    @MockitoBean
    private SmsService smsService;

    @MockitoBean
    private FcmService fcmService;

    @MockitoBean
    private NotificationRepository notificationRepo;

    private static final String USER_ID = "aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa";
    private static final String JWT_SECRET = "dev-secret-change-me-dev-secret-change-me";

    @BeforeEach
    void setUp() {
        when(smsService.isEnabled()).thenReturn(true);
    }

    // ── GET /api/v1/notifications ──────────────────────────────────────────────

    @Test
    void getMyNotifications_unauthenticated_returns401() throws Exception {
        mockMvc.perform(get("/api/v1/notifications"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @WithMockUser(username = USER_ID)
    void getMyNotifications_authenticated_returnsUserNotifications() throws Exception {
        Notification n = new Notification();
        n.setId(UUID.randomUUID());
        n.setUserId(UUID.fromString(USER_ID));
        n.setKind("FOCUS_BLOCK_STARTED");

        when(notificationRepo.findByUserIdOrderByCreatedAtDesc(UUID.fromString(USER_ID)))
                .thenReturn(List.of(n));

        mockMvc.perform(get("/api/v1/notifications"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray())
                .andExpect(jsonPath("$[0].kind").value("FOCUS_BLOCK_STARTED"));
    }

    @Test
    @WithMockUser(username = USER_ID)
    void getMyNotifications_empty_returnsEmptyList() throws Exception {
        when(notificationRepo.findByUserIdOrderByCreatedAtDesc(any())).thenReturn(List.of());

        mockMvc.perform(get("/api/v1/notifications"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isEmpty());
    }

    // ── POST /api/v1/notifications/test-email ─────────────────────────────────

    @Test
    @WithMockUser(roles = "ADMIN")
    void sendTestEmail_success_returns200() throws Exception {
        doNothing().when(emailService).sendTestEmail(anyString());

        mockMvc.perform(post("/api/v1/notifications/test-email")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"recipient@example.com\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("success"));
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void sendTestEmail_emailServiceFails_returns500() throws Exception {
        // Mail-Ausfall: EmailService wirft Exception
        doThrow(new RuntimeException("SMTP connection refused"))
                .when(emailService).sendTestEmail(anyString());

        mockMvc.perform(post("/api/v1/notifications/test-email")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"recipient@example.com\"}"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.status").value("error"));
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void sendTestEmail_noBodyUsesDefaultRecipient() throws Exception {
        doNothing().when(emailService).sendTestEmail("test@example.com");

        mockMvc.perform(post("/api/v1/notifications/test-email")
                        .with(csrf()))
                .andExpect(status().isOk());

        verify(emailService).sendTestEmail("test@example.com");
    }

    @Test
    @WithMockUser
    void sendTestEmail_nonAdmin_returns403() throws Exception {
        mockMvc.perform(post("/api/v1/notifications/test-email")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"recipient@example.com\"}"))
                .andExpect(status().isForbidden());

        verify(emailService, never()).sendTestEmail(anyString());
    }

    // ── POST /api/v1/notifications/test-sms ──────────────────────────────────

    @Test
    @WithMockUser(roles = "ADMIN")
    void sendTestSms_smsDisabled_returnsDisabledStatus() throws Exception {
        when(smsService.isEnabled()).thenReturn(false);

        mockMvc.perform(post("/api/v1/notifications/test-sms")
                        .with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("disabled"));
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void sendTestSms_noPhoneNumber_returns400() throws Exception {
        when(smsService.isEnabled()).thenReturn(true);

        // Empty body, no configured test number
        mockMvc.perform(post("/api/v1/notifications/test-sms")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"phoneNumber\":\"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value("error"));
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void sendTestSms_snsFails_returns500() throws Exception {
        when(smsService.isEnabled()).thenReturn(true);
        doThrow(new RuntimeException("SNS unavailable"))
                .when(smsService).sendTestSms(anyString());

        mockMvc.perform(post("/api/v1/notifications/test-sms")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"phoneNumber\":\"+41791234567\"}"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.status").value("error"));
    }

    // ── POST /api/v1/notifications/fcm-token ─────────────────────────────────

    @Test
    @WithMockUser(username = USER_ID)
    void registerFcmToken_validRequest_returns200() throws Exception {
        doNothing().when(fcmService).registerToken(any(), anyString());

        FcmTokenRequest req = new FcmTokenRequest(UUID.fromString(USER_ID), "fcm-device-token-xyz");

        mockMvc.perform(post("/api/v1/notifications/fcm-token")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ok"));

        verify(fcmService).registerToken(eq(UUID.fromString(USER_ID)), eq("fcm-device-token-xyz"));
    }

    @Test
    @WithMockUser(username = USER_ID)
    void registerFcmToken_blankToken_returns400() throws Exception {
        FcmTokenRequest req = new FcmTokenRequest(UUID.fromString(USER_ID), "   ");

        mockMvc.perform(post("/api/v1/notifications/fcm-token")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value("error"));

        verify(fcmService, never()).registerToken(any(), any());
    }

    @Test
    @WithMockUser(username = USER_ID)
    void registerFcmToken_androidFcmTokenField_returns200() throws Exception {
        mockMvc.perform(post("/api/v1/notifications/fcm-token")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fcmToken\":\"android-token-123\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ok"));

        verify(fcmService).registerToken(eq(UUID.fromString(USER_ID)), eq("android-token-123"));
    }

    @Test
    @WithMockUser(username = USER_ID)
    void registerFcmToken_forDifferentUser_returns403() throws Exception {
        FcmTokenRequest req = new FcmTokenRequest(UUID.fromString("bbbbbbbb-bbbb-bbbb-bbbb-bbbbbbbbbbbb"), "attacker-token");

        mockMvc.perform(post("/api/v1/notifications/fcm-token")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value("error"));

        verify(fcmService, never()).registerToken(any(), any());
    }

    @Test
    void registerFcmToken_validJwtAuthorizationHeader_returns200() throws Exception {
        mockMvc.perform(post("/api/v1/notifications/fcm-token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + buildToken(USER_ID, "USER"))
                        .content("{\"fcmToken\":\"jwt-device-token\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ok"));

        verify(fcmService).registerToken(eq(UUID.fromString(USER_ID)), eq("jwt-device-token"));
    }

    @Test
    void registerFcmToken_invalidJwtAuthorizationHeader_returns401() throws Exception {
        mockMvc.perform(post("/api/v1/notifications/fcm-token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer invalid.jwt")
                        .content("{\"fcmToken\":\"jwt-device-token\"}"))
                .andExpect(status().isUnauthorized());

        verify(fcmService, never()).registerToken(any(), any());
    }

    // ── DELETE /api/v1/notifications/fcm-token ────────────────────────────────

    @Test
    @WithMockUser(username = USER_ID)
    void unregisterFcmToken_validRequest_returns200() throws Exception {
        doNothing().when(fcmService).unregisterToken(any(), anyString());

        FcmTokenRequest req = new FcmTokenRequest(UUID.fromString(USER_ID), "fcm-device-token-xyz");

        mockMvc.perform(delete("/api/v1/notifications/fcm-token")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ok"));

        verify(fcmService).unregisterToken(eq(UUID.fromString(USER_ID)), eq("fcm-device-token-xyz"));
    }

    @Test
    @WithMockUser(username = USER_ID)
    void unregisterFcmToken_nullUserId_usesAuthenticatedUser_returns200() throws Exception {
        FcmTokenRequest req = new FcmTokenRequest(null, "some-token");

        mockMvc.perform(delete("/api/v1/notifications/fcm-token")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk());

        verify(fcmService).unregisterToken(eq(UUID.fromString(USER_ID)), eq("some-token"));
    }

    @Test
    @WithMockUser(username = USER_ID)
    void unregisterFcmToken_forDifferentUser_returns403() throws Exception {
        FcmTokenRequest req = new FcmTokenRequest(UUID.fromString("bbbbbbbb-bbbb-bbbb-bbbb-bbbbbbbbbbbb"), "attacker-token");

        mockMvc.perform(delete("/api/v1/notifications/fcm-token")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isForbidden());

        verify(fcmService, never()).unregisterToken(any(), any());
    }

    @Test
    @WithMockUser(username = USER_ID)
    void statusEndpoint_shouldNotExposeConfiguredRecipients() throws Exception {
        mockMvc.perform(get("/api/v1/notifications/status"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email.enabled").value(true))
                .andExpect(jsonPath("$.email.testRecipient").doesNotExist())
                .andExpect(jsonPath("$.sms.testNumber").doesNotExist());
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

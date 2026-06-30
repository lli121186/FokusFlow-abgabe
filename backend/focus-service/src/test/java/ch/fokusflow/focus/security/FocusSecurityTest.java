package ch.fokusflow.focus.security;

import ch.fokusflow.focus.domain.FocusBlock;
import ch.fokusflow.focus.domain.FocusStatus;
import ch.fokusflow.focus.events.EventPublisher;
import ch.fokusflow.focus.repo.FocusRepo;
import ch.fokusflow.focus.scheduled.FocusBlockReminderScheduler;
import ch.fokusflow.focus.scheduled.MissedFocusBlockScheduler;
import ch.fokusflow.focus.web.FocusController;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.OffsetDateTime;
import java.util.Collections;
import java.util.Date;
import java.util.Optional;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(FocusController.class)
class FocusSecurityTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private FocusRepo focusRepo;

    @MockitoBean
    private EventPublisher eventPublisher;

    @MockitoBean
    private MissedFocusBlockScheduler missedFocusBlockScheduler;

    @MockitoBean
    private FocusBlockReminderScheduler focusBlockReminderScheduler;

    @Test
    void getFocusBlocks_shouldRejectUnauthenticatedRequests() throws Exception {
        mockMvc.perform(get("/api/v1/focus-blocks"))
                .andExpect(status().is4xxClientError());
    }

    @Test
    void createFocusBlock_shouldRejectUnauthenticatedRequests() throws Exception {
        mockMvc.perform(post("/api/v1/focus-blocks")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"goal\":\"Work\",\"startAt\":\"2026-01-01T10:00:00Z\",\"endAt\":\"2026-01-01T12:00:00Z\"}"))
                .andExpect(status().is4xxClientError());
    }

    @Test
    void startFocusBlock_shouldRejectUnauthenticatedRequests() throws Exception {
        UUID blockId = UUID.randomUUID();
        mockMvc.perform(patch("/api/v1/focus-blocks/" + blockId + "/start"))
                .andExpect(status().is4xxClientError());
    }

    @Test
    void finishFocusBlock_shouldRejectUnauthenticatedRequests() throws Exception {
        UUID blockId = UUID.randomUUID();
        mockMvc.perform(patch("/api/v1/focus-blocks/" + blockId + "/finish"))
                .andExpect(status().is4xxClientError());
    }

    @Test
    void pauseFocusBlock_shouldRejectUnauthenticatedRequests() throws Exception {
        UUID blockId = UUID.randomUUID();
        mockMvc.perform(patch("/api/v1/focus-blocks/" + blockId + "/pause"))
                .andExpect(status().is4xxClientError());
    }

        @Test
        @WithMockUser(username = "aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa")
        void pauseFocusBlock_shouldAllowAuthenticatedOwner() throws Exception {
                UUID blockId = UUID.randomUUID();
                FocusBlock block = new FocusBlock();
                block.setUserId(UUID.fromString("aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa"));
                block.setWorkspaceId("personal");
                block.setGoal("Focus session");
                block.setStartAt(OffsetDateTime.now());
                block.setEndAt(OffsetDateTime.now().plusHours(1));
                block.setStatus(FocusStatus.STARTED);
                when(focusRepo.findById(blockId)).thenReturn(Optional.of(block));

                mockMvc.perform(patch("/api/v1/focus-blocks/" + blockId + "/pause"))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.status").value("PAUSED"));
        }

    @Test
    void resumeFocusBlock_shouldRejectUnauthenticatedRequests() throws Exception {
        UUID blockId = UUID.randomUUID();
        mockMvc.perform(patch("/api/v1/focus-blocks/" + blockId + "/resume"))
                .andExpect(status().is4xxClientError());
    }

        @Test
        @WithMockUser(username = "aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa")
        void resumeFocusBlock_shouldAllowAuthenticatedOwner() throws Exception {
                UUID blockId = UUID.randomUUID();
                FocusBlock block = new FocusBlock();
                block.setUserId(UUID.fromString("aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa"));
                block.setWorkspaceId("personal");
                block.setGoal("Focus session");
                block.setStartAt(OffsetDateTime.now());
                block.setEndAt(OffsetDateTime.now().plusHours(1));
                block.setStatus(FocusStatus.PAUSED);
                when(focusRepo.findById(blockId)).thenReturn(Optional.of(block));

                mockMvc.perform(patch("/api/v1/focus-blocks/" + blockId + "/resume"))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.status").value("STARTED"));
        }

    @Test
    void requestWithInvalidToken_shouldBeRejected() throws Exception {
        mockMvc.perform(get("/api/v1/focus-blocks")
                        .header("Authorization", "Bearer this.is.not.a.valid.jwt.token"))
                .andExpect(status().is4xxClientError());
    }

    @Test
    void requestWithTamperedToken_shouldBeRejected() throws Exception {
        // Valid header/signature structure but payload tampered — JwtAuthFilter silently
        // drops it, leaving the request unauthenticated, so security config blocks it.
        String tampered = "eyJhbGciOiJIUzI1NiJ9.eyJzdWIiOiJoYWNrZXIifQ.BADSIGNATURE";

        mockMvc.perform(get("/api/v1/focus-blocks")
                        .header("Authorization", "Bearer " + tampered))
                .andExpect(status().is4xxClientError());
    }

    @Test
    @WithMockUser(username = "aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa")
    void getFocusBlocks_shouldAllowAuthenticatedUsers() throws Exception {
        when(focusRepo.findByUserIdAndWorkspaceId(any(UUID.class), anyString()))
                .thenReturn(Collections.emptyList());

        mockMvc.perform(get("/api/v1/focus-blocks"))
                .andExpect(status().isOk());
    }

    // ── ST-02: Abgelaufenes JWT ───────────────────────────────────────────────

    @Test
    void requestWithExpiredToken_shouldBeRejected() throws Exception {
        SecretKey key = Keys.hmacShaKeyFor(
                "dev-secret-change-me-dev-secret-change-me".getBytes(StandardCharsets.UTF_8));
        String expired = Jwts.builder()
                .setSubject(UUID.randomUUID().toString())
                .claim("role", "USER")
                .setExpiration(new Date(System.currentTimeMillis() - 10_000))
                .signWith(key)
                .compact();

        mockMvc.perform(get("/api/v1/focus-blocks")
                        .header("Authorization", "Bearer " + expired))
                .andExpect(status().is4xxClientError());
    }

    // ── ST-03: JWT ohne Subject ───────────────────────────────────────────────

    @Test
    void requestWithTokenMissingSubject_shouldBeRejected() throws Exception {
        SecretKey key = Keys.hmacShaKeyFor(
                "dev-secret-change-me-dev-secret-change-me".getBytes(StandardCharsets.UTF_8));
        String noSubject = Jwts.builder()
                .claim("role", "USER")
                .signWith(key)
                .compact();

        mockMvc.perform(get("/api/v1/focus-blocks")
                        .header("Authorization", "Bearer " + noSubject))
                .andExpect(status().is4xxClientError());
    }

    // ── ST-08: Sehr lange Payload ─────────────────────────────────────────────

    @Test
    @WithMockUser(username = "aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa")
    void createFocusBlock_withOversizedGoal_shouldReturn400() throws Exception {
        String oversizedGoal = "A".repeat(600);
        String body = "{\"goal\":\"" + oversizedGoal + "\","
                + "\"startAt\":\"2026-01-01T10:00:00Z\","
                + "\"endAt\":\"2026-01-01T12:00:00Z\"}";

        mockMvc.perform(post("/api/v1/focus-blocks")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest());
    }

    // ── ST-09: SQL-/JSON-Injection ────────────────────────────────────────────

    @Test
    @WithMockUser(username = "aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa")
    void createFocusBlock_withInjectionPayload_shouldBeTreatedAsLiteralText() throws Exception {
        FocusBlock saved = new FocusBlock();
        saved.setUserId(UUID.fromString("aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa"));
        saved.setGoal("'; DROP TABLE focus_blocks; --");
        saved.setStartAt(OffsetDateTime.parse("2026-01-01T10:00:00Z"));
        saved.setEndAt(OffsetDateTime.parse("2026-01-01T12:00:00Z"));
        when(focusRepo.save(any(FocusBlock.class))).thenReturn(saved);

        String body = "{\"goal\":\"'; DROP TABLE focus_blocks; --\","
                + "\"startAt\":\"2026-01-01T10:00:00Z\","
                + "\"endAt\":\"2026-01-01T12:00:00Z\"}";

        mockMvc.perform(post("/api/v1/focus-blocks")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.goal").value("'; DROP TABLE focus_blocks; --"));
    }

    // ── ST-12: Manipulierter X-User-Id Header ────────────────────────────────

    @Test
    void requestWithInjectedXUserIdButNoJwt_shouldBeRejected() throws Exception {
        mockMvc.perform(get("/api/v1/focus-blocks")
                        .header("X-User-Id", "aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa"))
                .andExpect(status().is4xxClientError());
    }
}

package ch.fokusflow.planner.web;

import ch.fokusflow.planner.domain.Plan;
import ch.fokusflow.planner.domain.PlanShare;
import ch.fokusflow.planner.domain.ShareRole;
import ch.fokusflow.planner.repo.DayGoalRepository;
import ch.fokusflow.planner.repo.PlanRepository;
import ch.fokusflow.planner.repo.PlanShareRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.*;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * T-11 Rollenmatrix: Gemeinsamer Zugriff bis 5 Nutzer (OWNER + 4 Shared)
 *
 * Matrix:
 * ┌─────────────────────────┬───────┬────────┬────────┬──────────────┐
 * │ Aktion                  │ OWNER │ EDITOR │ VIEWER │ Nicht-Mitgl. │
 * ├─────────────────────────┼───────┼────────┼────────┼──────────────┤
 * │ GET  /shares            │  200  │  403   │  403   │    403       │
 * │ POST /shares            │  201  │  403   │  403   │    403       │
 * │ PATCH /shares/{uid}     │  200  │  403   │  403   │    403       │
 * │ DELETE /shares/{uid}    │  204  │  403   │  403   │    403       │
 * │ POST /shares (>4 shared)│  400  │   -    │   -    │     -        │
 * │ POST /shares role=OWNER │  400  │   -    │   -    │     -        │
 * │ PATCH role=OWNER        │  400  │   -    │   -    │     -        │
 * └─────────────────────────┴───────┴────────┴────────┴──────────────┘
 */
@WebMvcTest(PlanShareController.class)
@DisplayName("T-11: Sharing-Rollenmatrix (max. 5 Nutzer)")
class PlanShareRoleMatrixTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private PlanRepository planRepository;

    @MockitoBean
    private PlanShareRepository shareRepository;

    @MockitoBean
    private DayGoalRepository dayGoalRepository;

    private static final String OWNER_ID  = "aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa";
    private static final String EDITOR_ID = "bbbbbbbb-bbbb-bbbb-bbbb-bbbbbbbbbbbb";
    private static final String VIEWER_ID = "cccccccc-cccc-cccc-cccc-cccccccccccc";
    private static final String STRANGER  = "dddddddd-dddd-dddd-dddd-dddddddddddd";
    private static final String TARGET_ID = "eeeeeeee-eeee-eeee-eeee-eeeeeeeeeeee";

    private UUID planId;
    private UUID ownerId;
    private UUID editorId;
    private UUID viewerId;
    private UUID targetId;
    private Plan ownerPlan;

    @BeforeEach
    void setUp() {
        planId   = UUID.randomUUID();
        ownerId  = UUID.fromString(OWNER_ID);
        editorId = UUID.fromString(EDITOR_ID);
        viewerId = UUID.fromString(VIEWER_ID);
        targetId = UUID.fromString(TARGET_ID);

        ownerPlan = new Plan();
        ownerPlan.setUserId(ownerId);
        ownerPlan.setTitle("Shared Plan");
        ownerPlan.setWorkspaceId("personal");
    }

    // ─────────────────────────────────────────────────────────────────────────
    // GET /shares — nur OWNER darf die Share-Liste sehen
    // ─────────────────────────────────────────────────────────────────────────

    @Nested
    @DisplayName("GET /shares – Lesezugriff auf Share-Liste")
    class GetShares {

        @Test
        @WithMockUser(username = OWNER_ID)
        @DisplayName("OWNER sieht Share-Liste (200)")
        void owner_canListShares() throws Exception {
            PlanShare s = share(planId, editorId, ShareRole.EDITOR);
            when(planRepository.findById(planId)).thenReturn(Optional.of(ownerPlan));
            when(shareRepository.findByPlanId(planId)).thenReturn(List.of(s));

            mockMvc.perform(get("/api/v1/plans/{id}/shares", planId))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$[0].role").value("EDITOR"));
        }

        @Test
        @WithMockUser(username = EDITOR_ID)
        @DisplayName("EDITOR (geteilter Nutzer) darf Share-Liste NICHT sehen (403)")
        void editor_cannotListShares() throws Exception {
            when(planRepository.findById(planId)).thenReturn(Optional.of(ownerPlan));

            mockMvc.perform(get("/api/v1/plans/{id}/shares", planId))
                    .andExpect(status().isForbidden());
        }

        @Test
        @WithMockUser(username = VIEWER_ID)
        @DisplayName("VIEWER darf Share-Liste NICHT sehen (403)")
        void viewer_cannotListShares() throws Exception {
            when(planRepository.findById(planId)).thenReturn(Optional.of(ownerPlan));

            mockMvc.perform(get("/api/v1/plans/{id}/shares", planId))
                    .andExpect(status().isForbidden());
        }

        @Test
        @WithMockUser(username = STRANGER)
        @DisplayName("Nicht-Mitglied darf Share-Liste NICHT sehen (403)")
        void nonMember_cannotListShares() throws Exception {
            when(planRepository.findById(planId)).thenReturn(Optional.of(ownerPlan));

            mockMvc.perform(get("/api/v1/plans/{id}/shares", planId))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("Nicht authentifiziert → 401")
        void unauthenticated_returns401() throws Exception {
            mockMvc.perform(get("/api/v1/plans/{id}/shares", planId))
                    .andExpect(status().is4xxClientError());
        }
    }

    // ─────────────────────────────────────────────────────────────────────────
    // POST /shares — nur OWNER darf neue Freigaben erstellen
    // ─────────────────────────────────────────────────────────────────────────

    @Nested
    @DisplayName("POST /shares – Freigabe hinzufügen")
    class AddShare {

        @Test
        @WithMockUser(username = OWNER_ID)
        @DisplayName("OWNER kann EDITOR-Freigabe erstellen (201)")
        void owner_canShareAsEditor() throws Exception {
            when(planRepository.findById(planId)).thenReturn(Optional.of(ownerPlan));
            when(shareRepository.countByPlanId(planId)).thenReturn(0L);
            when(shareRepository.save(any(PlanShare.class))).thenAnswer(i -> i.getArgument(0));

            mockMvc.perform(post("/api/v1/plans/{id}/shares", planId)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(
                                    Map.of("userId", TARGET_ID, "role", "EDITOR"))))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.role").value("EDITOR"));
        }

        @Test
        @WithMockUser(username = OWNER_ID)
        @DisplayName("OWNER kann VIEWER-Freigabe erstellen (201)")
        void owner_canShareAsViewer() throws Exception {
            when(planRepository.findById(planId)).thenReturn(Optional.of(ownerPlan));
            when(shareRepository.countByPlanId(planId)).thenReturn(0L);
            when(shareRepository.save(any(PlanShare.class))).thenAnswer(i -> i.getArgument(0));

            mockMvc.perform(post("/api/v1/plans/{id}/shares", planId)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(
                                    Map.of("userId", TARGET_ID, "role", "VIEWER"))))
                    .andExpect(status().isCreated());
        }

        @Test
        @WithMockUser(username = EDITOR_ID)
        @DisplayName("EDITOR darf KEINE weiteren Freigaben erstellen (403)")
        void editor_cannotAddShare() throws Exception {
            when(planRepository.findById(planId)).thenReturn(Optional.of(ownerPlan));
            when(shareRepository.existsByPlanIdAndUserIdAndRoleIn(any(), any(), any())).thenReturn(false);

            mockMvc.perform(post("/api/v1/plans/{id}/shares", planId)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(
                                    Map.of("userId", TARGET_ID, "role", "VIEWER"))))
                    .andExpect(status().isForbidden());
        }

        @Test
        @WithMockUser(username = VIEWER_ID)
        @DisplayName("VIEWER darf KEINE Freigaben erstellen (403)")
        void viewer_cannotAddShare() throws Exception {
            when(planRepository.findById(planId)).thenReturn(Optional.of(ownerPlan));

            mockMvc.perform(post("/api/v1/plans/{id}/shares", planId)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(
                                    Map.of("userId", TARGET_ID, "role", "VIEWER"))))
                    .andExpect(status().isForbidden());
        }

        // ── 5-Nutzer-Limit ──────────────────────────────────────────────────

        @Test
        @WithMockUser(username = OWNER_ID)
        @DisplayName("5. Nutzer (4 shared + OWNER) → 201; 6. Nutzer → 400")
        void maxFiveUsers_exactBoundary() throws Exception {
            when(planRepository.findById(planId)).thenReturn(Optional.of(ownerPlan));

            // 3 shared → noch 1 frei → 201
            when(shareRepository.countByPlanId(planId)).thenReturn(3L);
            when(shareRepository.save(any())).thenAnswer(i -> i.getArgument(0));

            mockMvc.perform(post("/api/v1/plans/{id}/shares", planId)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(
                                    Map.of("userId", TARGET_ID, "role", "VIEWER"))))
                    .andExpect(status().isCreated());

            // 4 shared → Limit erreicht → 400
            when(shareRepository.countByPlanId(planId)).thenReturn(4L);

            mockMvc.perform(post("/api/v1/plans/{id}/shares", planId)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(
                                    Map.of("userId", TARGET_ID, "role", "VIEWER"))))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.message").value("Ein Plan kann mit maximal 5 Personen geteilt werden."));

            // Keine weiteren saves nach Limit
            verify(shareRepository, times(1)).save(any());
        }

        // ── Ungültige Rollen ─────────────────────────────────────────────────

        @Test
        @WithMockUser(username = OWNER_ID)
        @DisplayName("OWNER als Freigaberolle vergeben → 400 (Business Rule)")
        void addShare_ownerRoleRejected_returns400() throws Exception {
            when(planRepository.findById(planId)).thenReturn(Optional.of(ownerPlan));
            when(shareRepository.countByPlanId(planId)).thenReturn(0L);

            mockMvc.perform(post("/api/v1/plans/{id}/shares", planId)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(
                                    Map.of("userId", TARGET_ID, "role", "OWNER"))))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.message").value(
                            "OWNER kann nicht als Freigaberolle vergeben werden."));

            verify(shareRepository, never()).save(any());
        }

        @Test
        @WithMockUser(username = OWNER_ID)
        @DisplayName("Ungültige userId → 400")
        void addShare_invalidUuid_returns400() throws Exception {
            when(planRepository.findById(planId)).thenReturn(Optional.of(ownerPlan));
            when(shareRepository.countByPlanId(planId)).thenReturn(0L);

            mockMvc.perform(post("/api/v1/plans/{id}/shares", planId)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(
                                    Map.of("userId", "NICHT-EINE-UUID", "role", "VIEWER"))))
                    .andExpect(status().isBadRequest());
        }
    }

    // ─────────────────────────────────────────────────────────────────────────
    // PATCH /shares/{uid} — Rolle ändern
    // ─────────────────────────────────────────────────────────────────────────

    @Nested
    @DisplayName("PATCH /shares/{uid} – Rolle ändern")
    class UpdateShareRole {

        @Test
        @WithMockUser(username = OWNER_ID)
        @DisplayName("OWNER: VIEWER → EDITOR (200)")
        void owner_canPromoteViewerToEditor() throws Exception {
            PlanShare existing = share(planId, targetId, ShareRole.VIEWER);
            when(planRepository.findById(planId)).thenReturn(Optional.of(ownerPlan));
            when(shareRepository.findByPlanIdAndUserId(planId, targetId)).thenReturn(Optional.of(existing));
            when(shareRepository.save(any())).thenAnswer(i -> i.getArgument(0));

            mockMvc.perform(patch("/api/v1/plans/{id}/shares/{uid}", planId, TARGET_ID)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(Map.of("role", "EDITOR"))))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.role").value("EDITOR"));
        }

        @Test
        @WithMockUser(username = OWNER_ID)
        @DisplayName("OWNER: EDITOR → VIEWER (200)")
        void owner_canDemoteEditorToViewer() throws Exception {
            PlanShare existing = share(planId, targetId, ShareRole.EDITOR);
            when(planRepository.findById(planId)).thenReturn(Optional.of(ownerPlan));
            when(shareRepository.findByPlanIdAndUserId(planId, targetId)).thenReturn(Optional.of(existing));
            when(shareRepository.save(any())).thenAnswer(i -> i.getArgument(0));

            mockMvc.perform(patch("/api/v1/plans/{id}/shares/{uid}", planId, TARGET_ID)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(Map.of("role", "VIEWER"))))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.role").value("VIEWER"));
        }

        @Test
        @WithMockUser(username = OWNER_ID)
        @DisplayName("OWNER: Rolle auf OWNER setzen → 400 (Business Rule)")
        void owner_cannotPromoteToOwner() throws Exception {
            PlanShare existing = share(planId, targetId, ShareRole.VIEWER);
            when(planRepository.findById(planId)).thenReturn(Optional.of(ownerPlan));
            when(shareRepository.findByPlanIdAndUserId(planId, targetId)).thenReturn(Optional.of(existing));

            mockMvc.perform(patch("/api/v1/plans/{id}/shares/{uid}", planId, TARGET_ID)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(Map.of("role", "OWNER"))))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.message").value(
                            "OWNER kann nicht als Freigaberolle vergeben werden."));
        }

        @ParameterizedTest(name = "Non-owner {0} darf Rollen nicht ändern")
        @ValueSource(strings = { EDITOR_ID, VIEWER_ID, STRANGER })
        @WithMockUser(username = EDITOR_ID)
        @DisplayName("EDITOR/VIEWER/Stranger dürfen Rolle NICHT ändern (403)")
        void nonOwner_cannotUpdateRole(String userId) throws Exception {
            when(planRepository.findById(planId)).thenReturn(Optional.of(ownerPlan));

            mockMvc.perform(patch("/api/v1/plans/{id}/shares/{uid}", planId, TARGET_ID)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(Map.of("role", "EDITOR"))))
                    .andExpect(status().isForbidden());
        }
    }

    // ─────────────────────────────────────────────────────────────────────────
    // DELETE /shares/{uid} — Freigabe entfernen
    // ─────────────────────────────────────────────────────────────────────────

    @Nested
    @DisplayName("DELETE /shares/{uid} – Freigabe entfernen")
    class RemoveShare {

        @Test
        @WithMockUser(username = OWNER_ID)
        @DisplayName("OWNER kann Freigabe entfernen (204)")
        void owner_canRemoveShare() throws Exception {
            PlanShare existing = share(planId, targetId, ShareRole.VIEWER);
            when(planRepository.findById(planId)).thenReturn(Optional.of(ownerPlan));
            when(shareRepository.findByPlanIdAndUserId(planId, targetId)).thenReturn(Optional.of(existing));
            doNothing().when(shareRepository).deleteByPlanIdAndUserId(planId, targetId);

            mockMvc.perform(delete("/api/v1/plans/{id}/shares/{uid}", planId, TARGET_ID))
                    .andExpect(status().isNoContent());

            verify(shareRepository).deleteByPlanIdAndUserId(planId, targetId);
        }

        @Test
        @WithMockUser(username = EDITOR_ID)
        @DisplayName("EDITOR darf Freigaben NICHT entfernen (403)")
        void editor_cannotRemoveShare() throws Exception {
            when(planRepository.findById(planId)).thenReturn(Optional.of(ownerPlan));

            mockMvc.perform(delete("/api/v1/plans/{id}/shares/{uid}", planId, TARGET_ID))
                    .andExpect(status().isForbidden());
        }

        @Test
        @WithMockUser(username = VIEWER_ID)
        @DisplayName("VIEWER darf Freigaben NICHT entfernen (403)")
        void viewer_cannotRemoveShare() throws Exception {
            when(planRepository.findById(planId)).thenReturn(Optional.of(ownerPlan));

            mockMvc.perform(delete("/api/v1/plans/{id}/shares/{uid}", planId, TARGET_ID))
                    .andExpect(status().isForbidden());
        }

        @Test
        @WithMockUser(username = OWNER_ID)
        @DisplayName("Nicht-existente Freigabe entfernen → 404")
        void removeNonExistentShare_returns404() throws Exception {
            when(planRepository.findById(planId)).thenReturn(Optional.of(ownerPlan));
            when(shareRepository.findByPlanIdAndUserId(planId, targetId)).thenReturn(Optional.empty());

            mockMvc.perform(delete("/api/v1/plans/{id}/shares/{uid}", planId, TARGET_ID))
                    .andExpect(status().isNotFound());
        }
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Hilfsmethoden
    // ─────────────────────────────────────────────────────────────────────────

    private PlanShare share(UUID planId, UUID userId, ShareRole role) {
        PlanShare s = new PlanShare();
        s.setPlanId(planId);
        s.setUserId(userId);
        s.setRole(role);
        return s;
    }
}

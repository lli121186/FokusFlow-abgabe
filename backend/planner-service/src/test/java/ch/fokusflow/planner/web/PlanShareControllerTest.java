package ch.fokusflow.planner.web;

import ch.fokusflow.planner.domain.Plan;
import ch.fokusflow.planner.domain.PlanShare;
import ch.fokusflow.planner.domain.ShareRole;
import ch.fokusflow.planner.repo.DayGoalRepository;
import ch.fokusflow.planner.repo.PlanRepository;
import ch.fokusflow.planner.repo.PlanShareRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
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

@WebMvcTest(PlanShareController.class)
class PlanShareControllerTest {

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

    private static final String OWNER_ID = "aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa";
    private static final String OTHER_ID  = "bbbbbbbb-bbbb-bbbb-bbbb-bbbbbbbbbbbb";

    private UUID planId;
    private UUID ownerId;
    private UUID otherId;
    private Plan ownerPlan;

    @BeforeEach
    void setUp() {
        planId  = UUID.randomUUID();
        ownerId = UUID.fromString(OWNER_ID);
        otherId = UUID.fromString(OTHER_ID);

        ownerPlan = new Plan();
        ownerPlan.setUserId(ownerId);
        ownerPlan.setTitle("My Plan");
        ownerPlan.setWorkspaceId("personal");
    }

    // ── GET /api/v1/plans/{planId}/shares ──────────────────────────────────────

    @Test
    void getShares_unauthenticated_returns401() throws Exception {
        mockMvc.perform(get("/api/v1/plans/{planId}/shares", planId))
                .andExpect(status().is4xxClientError());
    }

    @Test
    @WithMockUser(username = OWNER_ID)
    void getShares_owner_returns200WithShareList() throws Exception {
        PlanShare share = new PlanShare();
        share.setPlanId(planId);
        share.setUserId(otherId);
        share.setRole(ShareRole.VIEWER);

        when(planRepository.findById(planId)).thenReturn(Optional.of(ownerPlan));
        when(shareRepository.findByPlanId(planId)).thenReturn(List.of(share));

        mockMvc.perform(get("/api/v1/plans/{planId}/shares", planId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray())
                .andExpect(jsonPath("$[0].role").value("VIEWER"));
    }

    @Test
    @WithMockUser(username = OTHER_ID)
    void getShares_nonOwnerWithoutShare_returns403() throws Exception {
        when(planRepository.findById(planId)).thenReturn(Optional.of(ownerPlan));
        when(shareRepository.existsByPlanIdAndUserIdAndRoleIn(eq(planId), eq(otherId), any()))
                .thenReturn(false);

        mockMvc.perform(get("/api/v1/plans/{planId}/shares", planId))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(username = OTHER_ID)
    void getShares_editorSharedUser_returns403() throws Exception {
        when(planRepository.findById(planId)).thenReturn(Optional.of(ownerPlan));

        mockMvc.perform(get("/api/v1/plans/{planId}/shares", planId))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(username = OWNER_ID)
    void getShares_planNotFound_returns403() throws Exception {
        when(planRepository.findById(planId)).thenReturn(Optional.empty());

        mockMvc.perform(get("/api/v1/plans/{planId}/shares", planId))
                .andExpect(status().isForbidden());
    }

    // ── POST /api/v1/plans/{planId}/shares ────────────────────────────────────

    @Test
    void addShare_unauthenticated_returns401() throws Exception {
        Map<String, String> body = Map.of("userId", otherId.toString(), "role", "VIEWER");

        mockMvc.perform(post("/api/v1/plans/{planId}/shares", planId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().is4xxClientError());
    }

    @Test
    @WithMockUser(username = OTHER_ID)
    void addShare_nonOwner_returns403() throws Exception {
        when(planRepository.findById(planId)).thenReturn(Optional.of(ownerPlan));
        when(shareRepository.existsByPlanIdAndUserIdAndRoleIn(any(), any(), any()))
                .thenReturn(false);

        Map<String, String> body = Map.of("userId", UUID.randomUUID().toString(), "role", "VIEWER");

        mockMvc.perform(post("/api/v1/plans/{planId}/shares", planId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(username = OWNER_ID)
    void addShare_owner_validRequest_returns201() throws Exception {
        when(planRepository.findById(planId)).thenReturn(Optional.of(ownerPlan));
        when(shareRepository.countByPlanId(planId)).thenReturn(0L);
        when(shareRepository.save(any(PlanShare.class))).thenAnswer(inv -> inv.getArgument(0));

        Map<String, String> body = Map.of("userId", otherId.toString(), "role", "VIEWER");

        mockMvc.perform(post("/api/v1/plans/{planId}/shares", planId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().isCreated());

        verify(shareRepository).save(any(PlanShare.class));
    }

    @Test
    @WithMockUser(username = OWNER_ID)
    void addShare_maxSharesReached_returns400() throws Exception {
        when(planRepository.findById(planId)).thenReturn(Optional.of(ownerPlan));
        when(shareRepository.countByPlanId(planId)).thenReturn(4L); // limit is 4

        Map<String, String> body = Map.of("userId", otherId.toString(), "role", "VIEWER");

        mockMvc.perform(post("/api/v1/plans/{planId}/shares", planId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").exists());

        verify(shareRepository, never()).save(any());
    }

    @Test
    @WithMockUser(username = OWNER_ID)
    void addShare_invalidUserId_returns400() throws Exception {
        when(planRepository.findById(planId)).thenReturn(Optional.of(ownerPlan));
        when(shareRepository.countByPlanId(planId)).thenReturn(0L);

        Map<String, String> body = Map.of("userId", "not-a-uuid", "role", "VIEWER");

        mockMvc.perform(post("/api/v1/plans/{planId}/shares", planId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().isBadRequest());
    }

    // ── PATCH /api/v1/plans/{planId}/shares/{targetUserId} ───────────────────

    @Test
    @WithMockUser(username = OTHER_ID)
    void updateShare_nonOwner_returns403() throws Exception {
        when(planRepository.findById(planId)).thenReturn(Optional.of(ownerPlan));
        when(shareRepository.existsByPlanIdAndUserIdAndRoleIn(any(), any(), any()))
                .thenReturn(false);

        Map<String, String> body = Map.of("role", "EDITOR");

        mockMvc.perform(patch("/api/v1/plans/{planId}/shares/{targetUserId}", planId, otherId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(username = OWNER_ID)
    void updateShare_shareNotFound_returns404() throws Exception {
        when(planRepository.findById(planId)).thenReturn(Optional.of(ownerPlan));
        when(shareRepository.findByPlanIdAndUserId(planId, otherId)).thenReturn(Optional.empty());

        Map<String, String> body = Map.of("role", "EDITOR");

        mockMvc.perform(patch("/api/v1/plans/{planId}/shares/{targetUserId}", planId, otherId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().isNotFound());
    }

    @Test
    @WithMockUser(username = OWNER_ID)
    void updateShare_owner_updatesRole() throws Exception {
        PlanShare existing = new PlanShare();
        existing.setPlanId(planId);
        existing.setUserId(otherId);
        existing.setRole(ShareRole.VIEWER);

        when(planRepository.findById(planId)).thenReturn(Optional.of(ownerPlan));
        when(shareRepository.findByPlanIdAndUserId(planId, otherId)).thenReturn(Optional.of(existing));
        when(shareRepository.save(any(PlanShare.class))).thenAnswer(inv -> inv.getArgument(0));

        Map<String, String> body = Map.of("role", "EDITOR");

        mockMvc.perform(patch("/api/v1/plans/{planId}/shares/{targetUserId}", planId, otherId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("EDITOR"));
    }

    // ── DELETE /api/v1/plans/{planId}/shares/{targetUserId} ──────────────────

    @Test
    @WithMockUser(username = OTHER_ID)
    void removeShare_nonOwner_returns403() throws Exception {
        when(planRepository.findById(planId)).thenReturn(Optional.of(ownerPlan));
        when(shareRepository.existsByPlanIdAndUserIdAndRoleIn(any(), any(), any()))
                .thenReturn(false);

        mockMvc.perform(delete("/api/v1/plans/{planId}/shares/{targetUserId}", planId, otherId))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(username = OWNER_ID)
    void removeShare_shareNotFound_returns404() throws Exception {
        when(planRepository.findById(planId)).thenReturn(Optional.of(ownerPlan));
        when(shareRepository.findByPlanIdAndUserId(planId, otherId)).thenReturn(Optional.empty());

        mockMvc.perform(delete("/api/v1/plans/{planId}/shares/{targetUserId}", planId, otherId))
                .andExpect(status().isNotFound());
    }

    @Test
    @WithMockUser(username = OWNER_ID)
    void removeShare_owner_returns204AndDeletesShare() throws Exception {
        PlanShare existing = new PlanShare();
        existing.setPlanId(planId);
        existing.setUserId(otherId);
        existing.setRole(ShareRole.VIEWER);

        when(planRepository.findById(planId)).thenReturn(Optional.of(ownerPlan));
        when(shareRepository.findByPlanIdAndUserId(planId, otherId)).thenReturn(Optional.of(existing));
        doNothing().when(shareRepository).deleteByPlanIdAndUserId(planId, otherId);

        mockMvc.perform(delete("/api/v1/plans/{planId}/shares/{targetUserId}", planId, otherId))
                .andExpect(status().isNoContent());

        verify(shareRepository).deleteByPlanIdAndUserId(planId, otherId);
    }
}

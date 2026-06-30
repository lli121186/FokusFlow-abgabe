package ch.fokusflow.planner.web;

import ch.fokusflow.planner.domain.DayGoal;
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

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.*;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(GoalController.class)
class GoalControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private DayGoalRepository goalRepository;

    @MockitoBean
    private PlanRepository planRepository;

    @MockitoBean
    private PlanShareRepository planShareRepository;

    private static final String USER_A = "aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa";
    private static final String USER_B = "bbbbbbbb-bbbb-bbbb-bbbb-bbbbbbbbbbbb";

    private UUID userAId;
    private DayGoal goalOwnedByUserA;

    @BeforeEach
    void setUp() {
        userAId = UUID.fromString(USER_A);

        goalOwnedByUserA = new DayGoal();
        goalOwnedByUserA.setId(UUID.randomUUID());
        goalOwnedByUserA.setUserId(userAId);
        goalOwnedByUserA.setWorkspaceId("personal");
        goalOwnedByUserA.setTitle("Finish report");
        goalOwnedByUserA.setCompleted(false);
        goalOwnedByUserA.setGoalDate(LocalDate.now());
        goalOwnedByUserA.setCreatedAt(OffsetDateTime.now());
    }

    // ── Authentication ────────────────────────────────────────────────────────

    @Test
    void getDailyGoals_shouldRejectUnauthenticatedRequests() throws Exception {
        mockMvc.perform(get("/api/v1/goals/daily"))
                .andExpect(status().is4xxClientError());
    }

    @Test
    void createGoal_shouldRejectUnauthenticatedRequests() throws Exception {
        mockMvc.perform(post("/api/v1/goals")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"New Goal\"}"))
                .andExpect(status().is4xxClientError());
    }

    // ── Happy path ────────────────────────────────────────────────────────────

    @Test
    @WithMockUser(username = USER_A)
    void getDailyGoals_shouldReturnTodaysGoalsForAuthenticatedUser() throws Exception {
        when(goalRepository.findByUserIdAndWorkspaceIdAndGoalDate(eq(userAId), eq("personal"), any(LocalDate.class)))
                .thenReturn(List.of(goalOwnedByUserA));

        mockMvc.perform(get("/api/v1/goals/daily"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray())
                .andExpect(jsonPath("$[0].title").value("Finish report"));
    }

    @Test
    @WithMockUser(username = USER_A)
    void createGoal_shouldReturn201_withValidBody() throws Exception {
        when(goalRepository.save(any(DayGoal.class))).thenReturn(goalOwnedByUserA);

        Map<String, Object> body = Map.of(
                "title", "Finish report",
                "date", LocalDate.now().toString()
        );

        mockMvc.perform(post("/api/v1/goals")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().isCreated());

        verify(goalRepository).save(any(DayGoal.class));
    }

    @Test
    @WithMockUser(username = USER_A)
    void updateGoal_shouldSucceed_forOwner() throws Exception {
        when(goalRepository.findById(goalOwnedByUserA.getId()))
                .thenReturn(Optional.of(goalOwnedByUserA));
        when(goalRepository.save(any(DayGoal.class))).thenReturn(goalOwnedByUserA);

        Map<String, Object> body = Map.of("title", "Updated title", "completed", true);

        mockMvc.perform(put("/api/v1/goals/" + goalOwnedByUserA.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().isOk());
    }

    @Test
    @WithMockUser(username = USER_A)
    void deleteGoal_shouldSucceed_forOwner() throws Exception {
        when(goalRepository.findById(goalOwnedByUserA.getId()))
                .thenReturn(Optional.of(goalOwnedByUserA));
        doNothing().when(goalRepository).delete(goalOwnedByUserA);

        mockMvc.perform(delete("/api/v1/goals/" + goalOwnedByUserA.getId()))
                .andExpect(status().isNoContent());
    }

    // ── Authorization ─────────────────────────────────────────────────────────

    @Test
    @WithMockUser(username = USER_B)
    void updateGoal_shouldForbid_whenUserDoesNotOwnGoal() throws Exception {
        when(goalRepository.findById(goalOwnedByUserA.getId()))
                .thenReturn(Optional.of(goalOwnedByUserA));

        Map<String, Object> body = Map.of("title", "Hijacked");

        mockMvc.perform(put("/api/v1/goals/" + goalOwnedByUserA.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().isForbidden());

        verify(goalRepository, never()).save(any());
    }

    @Test
    @WithMockUser(username = USER_B)
    void deleteGoal_shouldForbid_whenUserDoesNotOwnGoal() throws Exception {
        when(goalRepository.findById(goalOwnedByUserA.getId()))
                .thenReturn(Optional.of(goalOwnedByUserA));

        mockMvc.perform(delete("/api/v1/goals/" + goalOwnedByUserA.getId()))
                .andExpect(status().isForbidden());

        verify(goalRepository, never()).delete(any());
    }

    @Test
    @WithMockUser(username = USER_B)
    void scoreGoal_shouldForbid_whenUserDoesNotOwnGoal() throws Exception {
        when(goalRepository.findById(goalOwnedByUserA.getId()))
                .thenReturn(Optional.of(goalOwnedByUserA));

        Map<String, Integer> body = Map.of("score", 5);

        mockMvc.perform(put("/api/v1/goals/" + goalOwnedByUserA.getId() + "/score")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().isForbidden());
    }

    // ── Edge cases ────────────────────────────────────────────────────────────

    @Test
    @WithMockUser(username = USER_A)
    void updateGoal_shouldReturn404_whenGoalNotFound() throws Exception {
        UUID unknownId = UUID.randomUUID();
        when(goalRepository.findById(unknownId)).thenReturn(Optional.empty());

        mockMvc.perform(put("/api/v1/goals/" + unknownId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"irrelevant\"}"))
                .andExpect(status().isNotFound());
    }

    @Test
    @WithMockUser(username = USER_A)
    void getDailyGoals_shouldReturnBadRequest_forInvalidDateFormat() throws Exception {
        mockMvc.perform(get("/api/v1/goals/daily").param("date", "not-a-date"))
                .andExpect(status().isBadRequest());
    }
}

package ch.fokusflow.planner.web;

import ch.fokusflow.planner.domain.DayGoal;
import ch.fokusflow.planner.domain.Plan;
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
import java.util.*;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(PlanController.class)
class PlanControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private PlanRepository planRepository;

    @MockitoBean
    private DayGoalRepository goalRepository;

    @MockitoBean
    private PlanShareRepository shareRepository;

    private static final String TEST_USER_ID = "aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa";
    private static final String OTHER_USER_ID = "bbbbbbbb-bbbb-bbbb-bbbb-bbbbbbbbbbbb";

    private Plan testPlan;
    private UUID testUserId;

    @BeforeEach
    void setUp() {
        testUserId = UUID.fromString(TEST_USER_ID);

        testPlan = new Plan();
        testPlan.setUserId(testUserId);
        testPlan.setWorkspaceId("personal");
        testPlan.setTitle("Week Plan");
        testPlan.setWeekStart(LocalDate.now());
    }

    @Test
    void getPlans_shouldRejectUnauthenticatedRequests() throws Exception {
        mockMvc.perform(get("/api/v1/plans"))
                .andExpect(status().is4xxClientError());
    }

    @Test
    @WithMockUser(username = TEST_USER_ID)
    void getPlans_shouldReturnCurrentUsersPlans() throws Exception {
        when(planRepository.findByUserIdAndWorkspaceId(eq(testUserId), eq("personal")))
                .thenReturn(List.of(testPlan));

        mockMvc.perform(get("/api/v1/plans"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray())
                .andExpect(jsonPath("$[0].title").value("Week Plan"));

        verify(planRepository).findByUserIdAndWorkspaceId(eq(testUserId), eq("personal"));
    }

    @Test
    @WithMockUser(username = TEST_USER_ID)
    void getPlans_shouldReturnEmptyList_whenNoPlansExist() throws Exception {
        when(planRepository.findByUserIdAndWorkspaceId(any(UUID.class), anyString()))
                .thenReturn(Collections.emptyList());

        mockMvc.perform(get("/api/v1/plans"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray())
                .andExpect(jsonPath("$").isEmpty());
    }

    @Test
    @WithMockUser(username = TEST_USER_ID)
    void createPlan_shouldReturn201_withValidBody() throws Exception {
        when(planRepository.save(any(Plan.class))).thenReturn(testPlan);

        Map<String, String> body = Map.of(
                "title", "Week Plan",
                "weekStart", LocalDate.now().toString()
        );

        mockMvc.perform(post("/api/v1/plans")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().isCreated());

        verify(planRepository).save(any(Plan.class));
    }

    @Test
    void createPlan_shouldRejectUnauthenticatedRequests() throws Exception {
        Map<String, String> body = Map.of("title", "Week Plan", "weekStart", LocalDate.now().toString());

        mockMvc.perform(post("/api/v1/plans")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().is4xxClientError());
    }

    @Test
    @WithMockUser(username = TEST_USER_ID)
    void getPlans_shouldOnlyReturnCurrentUsersPlans_notOtherUsers() throws Exception {
        UUID otherUserId = UUID.fromString(OTHER_USER_ID);
        Plan otherPlan = new Plan();
        otherPlan.setUserId(otherUserId);
        otherPlan.setTitle("Other User's Plan");

        // Repository is queried with the authenticated user's ID — other plans never returned
        when(planRepository.findByUserIdAndWorkspaceId(eq(testUserId), anyString()))
                .thenReturn(List.of(testPlan));

        mockMvc.perform(get("/api/v1/plans"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].title").value("Week Plan"));

        verify(planRepository).findByUserIdAndWorkspaceId(eq(testUserId), anyString());
        verify(planRepository, never()).findByUserIdAndWorkspaceId(eq(otherUserId), anyString());
    }

    // ── Wochenfilter ──────────────────────────────────────────────────────────

    @Test
    @WithMockUser(username = TEST_USER_ID)
    void createPlan_shouldPersistSpecifiedWeekStart() throws Exception {
        LocalDate weekStart = LocalDate.of(2025, 1, 6);
        when(planRepository.save(any(Plan.class))).thenAnswer(inv -> inv.getArgument(0));

        Map<String, String> body = Map.of("title", "KW2", "weekStart", weekStart.toString());

        mockMvc.perform(post("/api/v1/plans")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().isCreated());

        verify(planRepository).save(argThat(p -> weekStart.equals(p.getWeekStart())));
    }

    @Test
    @WithMockUser(username = TEST_USER_ID)
    void createPlan_withoutWeekStart_defaultsToToday() throws Exception {
        when(planRepository.save(any(Plan.class))).thenAnswer(inv -> inv.getArgument(0));

        Map<String, String> body = Map.of("title", "No-week plan");

        mockMvc.perform(post("/api/v1/plans")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().isCreated());

        verify(planRepository).save(argThat(p -> p.getWeekStart() != null));
    }

    // ── Workspace-Isolation ───────────────────────────────────────────────────

    @Test
    @WithMockUser(username = TEST_USER_ID)
    void getPlans_withCustomWorkspaceHeader_shouldQueryThatWorkspace() throws Exception {
        when(planRepository.findByUserIdAndWorkspaceId(eq(testUserId), eq("team-alpha")))
                .thenReturn(List.of(testPlan));

        mockMvc.perform(get("/api/v1/plans").header("X-Workspace-Id", "team-alpha"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].title").value("Week Plan"));

        verify(planRepository).findByUserIdAndWorkspaceId(eq(testUserId), eq("team-alpha"));
    }

    @Test
    @WithMockUser(username = TEST_USER_ID)
    void getPlans_withBlankWorkspaceHeader_defaultsToPersonal() throws Exception {
        when(planRepository.findByUserIdAndWorkspaceId(eq(testUserId), eq("personal")))
                .thenReturn(Collections.emptyList());

        mockMvc.perform(get("/api/v1/plans").header("X-Workspace-Id", "  "))
                .andExpect(status().isOk());

        verify(planRepository).findByUserIdAndWorkspaceId(eq(testUserId), eq("personal"));
    }

    @Test
    @WithMockUser(username = TEST_USER_ID)
    void createPlan_shouldAssignWorkspaceFromHeader() throws Exception {
        when(planRepository.save(any(Plan.class))).thenAnswer(inv -> inv.getArgument(0));

        Map<String, String> body = Map.of("title", "Team Plan", "weekStart", LocalDate.now().toString());

        mockMvc.perform(post("/api/v1/plans")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body))
                        .header("X-Workspace-Id", "team-beta"))
                .andExpect(status().isCreated());

        verify(planRepository).save(argThat(p -> "team-beta".equals(p.getWorkspaceId())));
    }
}

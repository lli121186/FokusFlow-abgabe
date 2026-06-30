package ch.fokusflow.analytics.web;

import ch.fokusflow.analytics.domain.DailyMetrics;
import ch.fokusflow.analytics.repo.DailyMetricsRepo;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(AnalyticsController.class)
class AnalyticsControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private DailyMetricsRepo repo;

    private static final UUID USER_A = UUID.fromString("aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa");
    private static final UUID USER_B = UUID.fromString("bbbbbbbb-bbbb-bbbb-bbbb-bbbbbbbbbbbb");

    // ── GET /api/v1/analytics/overview ────────────────────────────────────────

    @Test
    void overview_unauthenticated_returns4xx() throws Exception {
        mockMvc.perform(get("/api/v1/analytics/overview")
                        .param("from", "2025-01-01")
                        .param("to", "2025-01-31")
                        .header("X-User-Id", USER_A.toString()))
                .andExpect(status().is4xxClientError());
    }

    @Test
    @WithMockUser
    void overview_filtersDateRange_returnsOnlyInRangeMetrics() throws Exception {
        DailyMetrics inRange  = buildMetrics(USER_A, LocalDate.of(2025, 1, 15));
        DailyMetrics tooEarly = buildMetrics(USER_A, LocalDate.of(2024, 12, 31));
        DailyMetrics tooLate  = buildMetrics(USER_A, LocalDate.of(2025, 2, 1));

        when(repo.findAll()).thenReturn(List.of(inRange, tooEarly, tooLate));

        mockMvc.perform(get("/api/v1/analytics/overview")
                        .param("from", "2025-01-01")
                        .param("to", "2025-01-31")
                        .header("X-User-Id", USER_A.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].day").value("2025-01-15"));
    }

    @Test
    @WithMockUser
    void overview_boundaryDatesIncluded_startAndEndDayReturned() throws Exception {
        DailyMetrics startDay = buildMetrics(USER_A, LocalDate.of(2025, 1, 1));
        DailyMetrics endDay   = buildMetrics(USER_A, LocalDate.of(2025, 1, 31));

        when(repo.findAll()).thenReturn(List.of(startDay, endDay));

        mockMvc.perform(get("/api/v1/analytics/overview")
                        .param("from", "2025-01-01")
                        .param("to", "2025-01-31")
                        .header("X-User-Id", USER_A.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2));
    }

    @Test
    @WithMockUser
    void overview_returnsEmptyList_whenNoMetricsExist() throws Exception {
        when(repo.findAll()).thenReturn(List.of());

        mockMvc.perform(get("/api/v1/analytics/overview")
                        .param("from", "2025-01-01")
                        .param("to", "2025-01-31")
                        .header("X-User-Id", USER_A.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isEmpty());
    }

    // ── Benutzertrennung ──────────────────────────────────────────────────────

    @Test
    @WithMockUser
    void overview_filtersbyUserId_doesNotReturnOtherUsersMetrics() throws Exception {
        DailyMetrics userAMetrics = buildMetrics(USER_A, LocalDate.of(2025, 1, 10));
        DailyMetrics userBMetrics = buildMetrics(USER_B, LocalDate.of(2025, 1, 10));

        when(repo.findAll()).thenReturn(List.of(userAMetrics, userBMetrics));

        mockMvc.perform(get("/api/v1/analytics/overview")
                        .param("from", "2025-01-01")
                        .param("to", "2025-01-31")
                        .header("X-User-Id", USER_A.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].userId").value(USER_A.toString()));
    }

    @Test
    @WithMockUser
    void overview_noMetricsForUser_returnsEmpty() throws Exception {
        DailyMetrics userBMetrics = buildMetrics(USER_B, LocalDate.of(2025, 1, 10));
        when(repo.findAll()).thenReturn(List.of(userBMetrics));

        mockMvc.perform(get("/api/v1/analytics/overview")
                        .param("from", "2025-01-01")
                        .param("to", "2025-01-31")
                        .header("X-User-Id", USER_A.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isEmpty());
    }

    // ── Fehlende Parameter ────────────────────────────────────────────────────

    @Test
    @WithMockUser
    void overview_missingFromParam_returns4xx() throws Exception {
        mockMvc.perform(get("/api/v1/analytics/overview")
                        .param("to", "2025-01-31")
                        .header("X-User-Id", USER_A.toString()))
                .andExpect(status().is4xxClientError());
    }

    @Test
    @WithMockUser
    void overview_missingXUserIdHeader_returns4xx() throws Exception {
        mockMvc.perform(get("/api/v1/analytics/overview")
                        .param("from", "2025-01-01")
                        .param("to", "2025-01-31"))
                .andExpect(status().is4xxClientError());
    }

    // ── Helper ────────────────────────────────────────────────────────────────

    private DailyMetrics buildMetrics(UUID userId, LocalDate day) {
        DailyMetrics m = new DailyMetrics();
        m.setUserId(userId);
        m.setDay(day);
        m.setBlocksDone(1);
        m.setFocusMinutes(60);
        return m;
    }
}

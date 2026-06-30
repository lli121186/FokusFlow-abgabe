package ch.fokusflow.reflection.web;

import ch.fokusflow.reflection.domain.Reflection;
import ch.fokusflow.reflection.events.EventPublisher;
import ch.fokusflow.reflection.repo.ReflectionRepo;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.OffsetDateTime;
import java.util.*;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(ReflectionController.class)
class ReflectionControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private ReflectionRepo reflectionRepo;

    @MockitoBean
    private EventPublisher eventPublisher;

    private static final String TEST_USER = "aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa";
    private UUID testUserId;
    private UUID testFocusBlockId;
    private Reflection testReflection;

    @BeforeEach
    void setUp() {
        testUserId = UUID.fromString(TEST_USER);
        testFocusBlockId = UUID.randomUUID();

        testReflection = new Reflection();
        testReflection.setId(UUID.randomUUID());
        testReflection.setUserId(testUserId);
        testReflection.setFocusBlockId(testFocusBlockId);
        testReflection.setScore(8);
        testReflection.setNote("Good session");
        testReflection.setCreatedAt(OffsetDateTime.now());
    }

    // ── GET /api/v1/reflections ───────────────────────────────────────────────

    @Test
    void mine_shouldRejectUnauthenticatedRequests() throws Exception {
        mockMvc.perform(get("/api/v1/reflections"))
                .andExpect(status().is4xxClientError());
    }

    @Test
    @WithMockUser(username = TEST_USER)
    void mine_shouldReturnUserReflections() throws Exception {
        when(reflectionRepo.findByUserId(testUserId)).thenReturn(List.of(testReflection));

        mockMvc.perform(get("/api/v1/reflections"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray())
                .andExpect(jsonPath("$[0].id").value(testReflection.getId().toString()))
                .andExpect(jsonPath("$[0].score").value(8))
                .andExpect(jsonPath("$[0].note").value("Good session"));

        verify(reflectionRepo).findByUserId(testUserId);
    }

    @Test
    @WithMockUser(username = TEST_USER)
    void mine_shouldReturnEmptyList_whenNoReflections() throws Exception {
        when(reflectionRepo.findByUserId(testUserId)).thenReturn(Collections.emptyList());

        mockMvc.perform(get("/api/v1/reflections"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray())
                .andExpect(jsonPath("$").isEmpty());
    }

    // ── GET /api/v1/reflections/today ─────────────────────────────────────────

    @Test
    void getToday_shouldRejectUnauthenticatedRequests() throws Exception {
        mockMvc.perform(get("/api/v1/reflections/today"))
                .andExpect(status().is4xxClientError());
    }

    @Test
    @WithMockUser(username = TEST_USER)
    void getToday_shouldReturnOnlyTodaysReflections() throws Exception {
        Reflection yesterday = new Reflection();
        yesterday.setId(UUID.randomUUID());
        yesterday.setUserId(testUserId);
        yesterday.setFocusBlockId(testFocusBlockId);
        yesterday.setCreatedAt(OffsetDateTime.now().minusDays(1));

        when(reflectionRepo.findByUserId(testUserId)).thenReturn(List.of(testReflection, yesterday));

        mockMvc.perform(get("/api/v1/reflections/today"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(testReflection.getId().toString()));
    }

    @Test
    @WithMockUser(username = TEST_USER)
    void getToday_shouldReturnEmptyList_whenNoReflectionsToday() throws Exception {
        Reflection old = new Reflection();
        old.setId(UUID.randomUUID());
        old.setUserId(testUserId);
        old.setFocusBlockId(testFocusBlockId);
        old.setCreatedAt(OffsetDateTime.now().minusDays(2));

        when(reflectionRepo.findByUserId(testUserId)).thenReturn(List.of(old));

        mockMvc.perform(get("/api/v1/reflections/today"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isEmpty());
    }

    // ── GET /api/v1/reflections/summary ──────────────────────────────────────

    @Test
    void summary_shouldRejectUnauthenticatedRequests() throws Exception {
        mockMvc.perform(get("/api/v1/reflections/summary"))
                .andExpect(status().is4xxClientError());
    }

    @Test
    @WithMockUser(username = TEST_USER)
    void summary_shouldReturnZeros_whenNoReflections() throws Exception {
        when(reflectionRepo.findByUserId(testUserId)).thenReturn(Collections.emptyList());

        mockMvc.perform(get("/api/v1/reflections/summary"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.count").value(0))
                .andExpect(jsonPath("$.completedGoals").value(0))
                .andExpect(jsonPath("$.average").value((Object) null));
    }

    @Test
    @WithMockUser(username = TEST_USER)
    void summary_shouldCalculateAverageScore() throws Exception {
        when(reflectionRepo.findByUserId(testUserId))
                .thenReturn(List.of(buildReflection(6), buildReflection(10)));

        mockMvc.perform(get("/api/v1/reflections/summary"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.count").value(2))
                .andExpect(jsonPath("$.average").value(8.0))
                .andExpect(jsonPath("$.completedGoals").value(2));
    }

    @Test
    @WithMockUser(username = TEST_USER)
    void summary_shouldCountCorrectly_withOneReflection() throws Exception {
        when(reflectionRepo.findByUserId(testUserId)).thenReturn(List.of(testReflection));

        mockMvc.perform(get("/api/v1/reflections/summary"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.count").value(1))
                .andExpect(jsonPath("$.completedGoals").value(1));
    }

    // ── POST /api/v1/reflections ──────────────────────────────────────────────

    @Test
    void create_shouldRejectUnauthenticatedRequests() throws Exception {
        Map<String, Object> body = Map.of("focusBlockId", testFocusBlockId.toString());

        mockMvc.perform(post("/api/v1/reflections")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().is4xxClientError());
    }

    @Test
    @WithMockUser(username = TEST_USER)
    void create_shouldCreateReflection_withAllFields() throws Exception {
        when(reflectionRepo.save(any(Reflection.class))).thenReturn(testReflection);

        Map<String, Object> body = new HashMap<>();
        body.put("focusBlockId", testFocusBlockId.toString());
        body.put("score", 8);
        body.put("note", "Good session");

        mockMvc.perform(post("/api/v1/reflections")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").exists())
                .andExpect(jsonPath("$.score").value(8))
                .andExpect(jsonPath("$.note").value("Good session"));

        verify(reflectionRepo).save(any(Reflection.class));
        verify(eventPublisher).publish(eq("reflection.created"), any());
    }

    @Test
    @WithMockUser(username = TEST_USER)
    void create_shouldSucceed_withOnlyFocusBlockId() throws Exception {
        Reflection minimal = new Reflection();
        minimal.setId(UUID.randomUUID());
        minimal.setUserId(testUserId);
        minimal.setFocusBlockId(testFocusBlockId);
        when(reflectionRepo.save(any(Reflection.class))).thenReturn(minimal);

        Map<String, Object> body = Map.of("focusBlockId", testFocusBlockId.toString());

        mockMvc.perform(post("/api/v1/reflections")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").exists());

        verify(reflectionRepo).save(any(Reflection.class));
    }

    @Test
    @WithMockUser(username = TEST_USER)
    void create_shouldReturn400_whenFocusBlockIdMissing() throws Exception {
        Map<String, Object> body = Map.of("score", 8);

        mockMvc.perform(post("/api/v1/reflections")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().isBadRequest());

        verify(reflectionRepo, never()).save(any());
    }

    @Test
    @WithMockUser(username = TEST_USER)
    void create_shouldReturn400_whenFocusBlockIdIsInvalidUUID() throws Exception {
        Map<String, Object> body = Map.of("focusBlockId", "not-a-uuid");

        mockMvc.perform(post("/api/v1/reflections")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().isBadRequest());

        verify(reflectionRepo, never()).save(any());
    }

    @Test
    @WithMockUser(username = TEST_USER)
    void create_shouldReturn400_whenScoreIsNotAnInteger() throws Exception {
        Map<String, Object> body = new HashMap<>();
        body.put("focusBlockId", testFocusBlockId.toString());
        body.put("score", "not-a-number");

        mockMvc.perform(post("/api/v1/reflections")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().isBadRequest());

        verify(reflectionRepo, never()).save(any());
    }

    // ── Score-Grenzen ─────────────────────────────────────────────────────────

    @Test
    @WithMockUser(username = TEST_USER)
    void create_shouldAcceptScoreAtLowerBound_1() throws Exception {
        when(reflectionRepo.save(any(Reflection.class))).thenReturn(buildReflection(1));

        Map<String, Object> body = new HashMap<>();
        body.put("focusBlockId", testFocusBlockId.toString());
        body.put("score", 1);

        mockMvc.perform(post("/api/v1/reflections")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.score").value(1));
    }

    @Test
    @WithMockUser(username = TEST_USER)
    void create_shouldAcceptScoreAtUpperBound_10() throws Exception {
        when(reflectionRepo.save(any(Reflection.class))).thenReturn(buildReflection(10));

        Map<String, Object> body = new HashMap<>();
        body.put("focusBlockId", testFocusBlockId.toString());
        body.put("score", 10);

        mockMvc.perform(post("/api/v1/reflections")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.score").value(10));
    }

    @Test
    @WithMockUser(username = TEST_USER)
    void create_scoreZero_acceptedWithoutRangeValidation() throws Exception {
        // No 1–10 range enforcement at controller level — integer parsing succeeds
        when(reflectionRepo.save(any(Reflection.class))).thenReturn(buildReflection(0));

        Map<String, Object> body = new HashMap<>();
        body.put("focusBlockId", testFocusBlockId.toString());
        body.put("score", 0);

        mockMvc.perform(post("/api/v1/reflections")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().isOk());
    }

    @Test
    @WithMockUser(username = TEST_USER)
    void create_scoreAboveUpperBound_acceptedWithoutRangeValidation() throws Exception {
        // No 1–10 range enforcement at controller level — integer parsing succeeds
        when(reflectionRepo.save(any(Reflection.class))).thenReturn(buildReflection(11));

        Map<String, Object> body = new HashMap<>();
        body.put("focusBlockId", testFocusBlockId.toString());
        body.put("score", 11);

        mockMvc.perform(post("/api/v1/reflections")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().isOk());
    }

    // ── Ownership ─────────────────────────────────────────────────────────────

    @Test
    @WithMockUser(username = TEST_USER)
    void mine_repoAlwaysCalledWithAuthenticatedUserId_neverOtherUser() throws Exception {
        UUID otherUserId = UUID.fromString("bbbbbbbb-bbbb-bbbb-bbbb-bbbbbbbbbbbb");
        when(reflectionRepo.findByUserId(testUserId)).thenReturn(List.of(testReflection));

        mockMvc.perform(get("/api/v1/reflections"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].userId").value(testUserId.toString()));

        verify(reflectionRepo).findByUserId(testUserId);
        verify(reflectionRepo, never()).findByUserId(otherUserId);
    }

    @Test
    @WithMockUser(username = TEST_USER)
    void create_userIdTakenFromAuth_notFromBody() throws Exception {
        when(reflectionRepo.save(any(Reflection.class))).thenReturn(testReflection);

        Map<String, Object> body = new HashMap<>();
        body.put("focusBlockId", testFocusBlockId.toString());
        body.put("score", 7);

        mockMvc.perform(post("/api/v1/reflections")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().isOk());

        // userId on the saved entity comes from auth.getName(), not from the request body
        verify(reflectionRepo).save(argThat(r -> testUserId.equals(r.getUserId())));
    }

    // ── Event-Publikation ─────────────────────────────────────────────────────

    @Test
    @WithMockUser(username = TEST_USER)
    void create_shouldPublishReflectionCreatedEvent() throws Exception {
        when(reflectionRepo.save(any(Reflection.class))).thenReturn(testReflection);

        Map<String, Object> body = new HashMap<>();
        body.put("focusBlockId", testFocusBlockId.toString());
        body.put("score", 8);

        mockMvc.perform(post("/api/v1/reflections")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().isOk());

        verify(eventPublisher).publish(eq("reflection.created"), argThat((Map<String, Object> payload) ->
                payload.containsKey("userId") && payload.containsKey("reflectionId")));
    }

    @Test
    @WithMockUser(username = TEST_USER)
    void create_whenRepoFails_shouldNotPublishEvent() throws Exception {
        when(reflectionRepo.save(any(Reflection.class)))
                .thenThrow(new RuntimeException("DB unavailable"));

        Map<String, Object> body = new HashMap<>();
        body.put("focusBlockId", testFocusBlockId.toString());

        mockMvc.perform(post("/api/v1/reflections")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().is5xxServerError());

        verify(eventPublisher, never()).publish(anyString(), any());
    }

    // ── Helper ────────────────────────────────────────────────────────────────

    private Reflection buildReflection(int score) {
        Reflection r = new Reflection();
        r.setId(UUID.randomUUID());
        r.setUserId(testUserId);
        r.setFocusBlockId(testFocusBlockId);
        r.setScore(score);
        r.setCreatedAt(OffsetDateTime.now());
        return r;
    }
}

package ch.fokusflow.focus.web;

import ch.fokusflow.focus.domain.FocusBlock;
import ch.fokusflow.focus.domain.FocusStatus;
import ch.fokusflow.focus.events.EventPublisher;
import ch.fokusflow.focus.repo.FocusRepo;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

import java.time.OffsetDateTime;
import java.util.*;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(FocusController.class)
class FocusControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private FocusRepo focusRepo;

    @MockitoBean
    private EventPublisher eventPublisher;

    private FocusBlock testBlock;
    private UUID testUserId;

    private static final String TEST_WORKSPACE = "default";
    private static final String TEST_USER_ID = "aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa";

    @BeforeEach
    void setUp() {
        testUserId = UUID.fromString(TEST_USER_ID);
        testBlock = new FocusBlock();
        testBlock.setId(UUID.randomUUID());
        testBlock.setUserId(testUserId);
        testBlock.setWorkspaceId(TEST_WORKSPACE);
        testBlock.setGoal("Deep Work");
        testBlock.setStartAt(OffsetDateTime.now());
        testBlock.setEndAt(OffsetDateTime.now().plusHours(2));
        testBlock.setStatus(FocusStatus.PLANNED);
    }

    @Test
    @WithMockUser(username = TEST_USER_ID)
    void mine_shouldReturnUsersFocusBlocks() throws Exception {
        // Given
        List<FocusBlock> blocks = Arrays.asList(testBlock);
        when(focusRepo.findByUserIdAndWorkspaceId(any(UUID.class), anyString())).thenReturn(blocks);

        // When & Then
        mockMvc.perform(get("/api/v1/focus-blocks"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray())
                .andExpect(jsonPath("$[0].id").value(testBlock.getId().toString()))
                .andExpect(jsonPath("$[0].goal").value("Deep Work"));

        verify(focusRepo, times(1)).findByUserIdAndWorkspaceId(any(UUID.class), anyString());
    }

    @Test
    @WithMockUser(username = TEST_USER_ID)
    void getById_shouldReturnFocusBlock_whenExists() throws Exception {
        // Given
        UUID blockId = testBlock.getId();
        when(focusRepo.findById(blockId)).thenReturn(Optional.of(testBlock));

        // When & Then
        mockMvc.perform(get("/api/v1/focus-blocks/" + blockId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(blockId.toString()))
                .andExpect(jsonPath("$.goal").value("Deep Work"));

        verify(focusRepo, times(1)).findById(blockId);
    }

    @Test
    @WithMockUser(username = TEST_USER_ID)
    void getById_shouldReturn404_whenNotFound() throws Exception {
        // Given
        UUID blockId = UUID.randomUUID();
        when(focusRepo.findById(blockId)).thenReturn(Optional.empty());

        // When & Then
        mockMvc.perform(get("/api/v1/focus-blocks/" + blockId))
                .andExpect(status().isNotFound());

        verify(focusRepo, times(1)).findById(blockId);
    }

    @Test
    @WithMockUser(username = TEST_USER_ID)
    void create_shouldCreateNewFocusBlock() throws Exception {
        // Given
        OffsetDateTime startAt = OffsetDateTime.now();
        OffsetDateTime endAt = startAt.plusHours(2);
        OffsetDateTime checkupAt = startAt.plusHours(1);

        Map<String, String> createRequest = Map.of(
                "goal", "Study Session",
                "startAt", startAt.toString(),
                "endAt", endAt.toString(),
                "color", "#FF5733",
                "description", "Prepare for exam",
                "checkupAt", checkupAt.toString()
        );

        FocusBlock savedBlock = new FocusBlock();
        savedBlock.setId(UUID.randomUUID());
        savedBlock.setUserId(testUserId);
        savedBlock.setGoal("Study Session");
        savedBlock.setStartAt(startAt);
        savedBlock.setEndAt(endAt);
        savedBlock.setColor("#FF5733");
        savedBlock.setDescription("Prepare for exam");
        savedBlock.setCheckupAt(checkupAt);

        when(focusRepo.save(any(FocusBlock.class))).thenReturn(savedBlock);

        // When & Then
        mockMvc.perform(post("/api/v1/focus-blocks")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(createRequest)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").exists())
                .andExpect(jsonPath("$.goal").value("Study Session"))
                .andExpect(jsonPath("$.color").value("#FF5733"))
                .andExpect(jsonPath("$.description").value("Prepare for exam"));

        verify(focusRepo, times(1)).save(any(FocusBlock.class));
        verify(eventPublisher, times(1)).publish(eq("focus.created"), any());
    }

    @Test
    @WithMockUser(username = TEST_USER_ID)
    void create_shouldUseDefaults_whenOptionalFieldsMissing() throws Exception {
        // Given
        OffsetDateTime startAt = OffsetDateTime.now();
        OffsetDateTime endAt = startAt.plusHours(1);

        Map<String, String> createRequest = Map.of(
                "startAt", startAt.toString(),
                "endAt", endAt.toString()
        );

        FocusBlock savedBlock = new FocusBlock();
        savedBlock.setUserId(testUserId);
        savedBlock.setGoal("Deep Work");
        savedBlock.setStartAt(startAt);
        savedBlock.setEndAt(endAt);

        when(focusRepo.save(any(FocusBlock.class))).thenReturn(savedBlock);

        // When & Then
        mockMvc.perform(post("/api/v1/focus-blocks")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(createRequest)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.goal").value("Deep Work"));

        verify(focusRepo, times(1)).save(any(FocusBlock.class));
    }

    @Test
    @WithMockUser(username = TEST_USER_ID)
    void start_shouldUpdateBlockStatusToStarted() throws Exception {
        // Given
        UUID blockId = testBlock.getId();
        when(focusRepo.findById(blockId)).thenReturn(Optional.of(testBlock));
        when(focusRepo.save(any(FocusBlock.class))).thenReturn(testBlock);

        // When & Then
        mockMvc.perform(patch("/api/v1/focus-blocks/" + blockId + "/start"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("STARTED"));

        verify(focusRepo, times(1)).findById(blockId);
        verify(focusRepo, times(1)).save(testBlock);
        verify(eventPublisher, times(1)).publish(eq("focus.started"), any());
    }

    @Test
    @WithMockUser(username = TEST_USER_ID)
    void start_shouldCalculateCheckupTime() throws Exception {
        // Given
        UUID blockId = testBlock.getId();
        OffsetDateTime startAt = OffsetDateTime.now();
        OffsetDateTime endAt = startAt.plusHours(2);
        testBlock.setStartAt(startAt);
        testBlock.setEndAt(endAt);

        when(focusRepo.findById(blockId)).thenReturn(Optional.of(testBlock));
        when(focusRepo.save(any(FocusBlock.class))).thenReturn(testBlock);

        // When & Then
        mockMvc.perform(patch("/api/v1/focus-blocks/" + blockId + "/start"))
                .andExpect(status().isOk());

        verify(eventPublisher, times(1)).publish(eq("focus.started"), argThat(event -> 
            event instanceof ch.fokusflow.focus.events.FocusEvent && 
            ((ch.fokusflow.focus.events.FocusEvent) event).data().containsKey("checkupAt")
        ));
    }

    @Test
    @WithMockUser(username = TEST_USER_ID)
    void finish_shouldUpdateBlockStatusToFinished() throws Exception {
        // Given
        UUID blockId = testBlock.getId();
        testBlock.setStatus(FocusStatus.STARTED);
        when(focusRepo.findById(blockId)).thenReturn(Optional.of(testBlock));
        when(focusRepo.save(any(FocusBlock.class))).thenReturn(testBlock);

        // When & Then
        mockMvc.perform(patch("/api/v1/focus-blocks/" + blockId + "/finish"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("FINISHED"));

        verify(focusRepo, times(1)).findById(blockId);
        verify(focusRepo, times(1)).save(testBlock);
        verify(eventPublisher, times(1)).publish(eq("focus.finished"), any());
    }

    @Test
    @WithMockUser(username = TEST_USER_ID)
    void mine_shouldReturnEmptyList_whenNoBlocksExist() throws Exception {
        // Given
        when(focusRepo.findByUserIdAndWorkspaceId(any(UUID.class), anyString())).thenReturn(Collections.emptyList());

        // When & Then
        mockMvc.perform(get("/api/v1/focus-blocks"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray())
                .andExpect(jsonPath("$").isEmpty());

        verify(focusRepo, times(1)).findByUserIdAndWorkspaceId(any(UUID.class), anyString());
    }
}

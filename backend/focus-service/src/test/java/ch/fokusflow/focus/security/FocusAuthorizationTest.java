package ch.fokusflow.focus.security;

import ch.fokusflow.focus.domain.FocusBlock;
import ch.fokusflow.focus.domain.FocusStatus;
import ch.fokusflow.focus.events.EventPublisher;
import ch.fokusflow.focus.repo.FocusRepo;
import ch.fokusflow.focus.scheduled.FocusBlockReminderScheduler;
import ch.fokusflow.focus.scheduled.MissedFocusBlockScheduler;
import ch.fokusflow.focus.web.FocusController;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.OffsetDateTime;
import java.util.Optional;
import java.util.UUID;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Ownership-enforcement tests: USER_B must be denied access to USER_A's blocks
 * on all read-by-id, mutating, and lifecycle endpoints.
 */
@WebMvcTest(FocusController.class)
class FocusAuthorizationTest {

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

    private static final String USER_A = "aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa";
    private static final String USER_B = "bbbbbbbb-bbbb-bbbb-bbbb-bbbbbbbbbbbb";

    private UUID blockId;
    private FocusBlock blockOwnedByUserA;

    @BeforeEach
    void setUp() {
        blockId = UUID.randomUUID();
        blockOwnedByUserA = new FocusBlock();
        blockOwnedByUserA.setUserId(UUID.fromString(USER_A));
        blockOwnedByUserA.setWorkspaceId("personal");
        blockOwnedByUserA.setGoal("User A's private work");
        blockOwnedByUserA.setStartAt(OffsetDateTime.now());
        blockOwnedByUserA.setEndAt(OffsetDateTime.now().plusHours(2));
        blockOwnedByUserA.setStatus(FocusStatus.PLANNED);
    }

    @Test
    @WithMockUser(username = USER_B)
    void getById_shouldForbidUserBFromReadingUserAsBlock() throws Exception {
        when(focusRepo.findById(blockId)).thenReturn(Optional.of(blockOwnedByUserA));

        mockMvc.perform(get("/api/v1/focus-blocks/" + blockId))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(username = USER_B)
    void update_shouldForbidUserBFromModifyingUserAsBlock() throws Exception {
        when(focusRepo.findById(blockId)).thenReturn(Optional.of(blockOwnedByUserA));

        mockMvc.perform(put("/api/v1/focus-blocks/" + blockId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"goal\":\"Hijacked goal\"}"))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(username = USER_B)
    void delete_shouldForbidUserBFromDeletingUserAsBlock() throws Exception {
        when(focusRepo.findById(blockId)).thenReturn(Optional.of(blockOwnedByUserA));

        mockMvc.perform(delete("/api/v1/focus-blocks/" + blockId))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(username = USER_B)
    void start_shouldForbidUserBFromStartingUserAsBlock() throws Exception {
        when(focusRepo.findById(blockId)).thenReturn(Optional.of(blockOwnedByUserA));

        mockMvc.perform(patch("/api/v1/focus-blocks/" + blockId + "/start"))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(username = USER_B)
    void finish_shouldForbidUserBFromFinishingUserAsBlock() throws Exception {
        when(focusRepo.findById(blockId)).thenReturn(Optional.of(blockOwnedByUserA));

        mockMvc.perform(patch("/api/v1/focus-blocks/" + blockId + "/finish"))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(username = USER_B)
    void pause_shouldForbidUserBFromPausingUserAsBlock() throws Exception {
        FocusBlock started = new FocusBlock();
        started.setUserId(UUID.fromString(USER_A));
        started.setWorkspaceId("personal");
        started.setGoal("User A's work");
        started.setStartAt(OffsetDateTime.now());
        started.setEndAt(OffsetDateTime.now().plusHours(1));
        started.setStatus(FocusStatus.STARTED);
        when(focusRepo.findById(blockId)).thenReturn(Optional.of(started));

        mockMvc.perform(patch("/api/v1/focus-blocks/" + blockId + "/pause"))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(username = USER_B)
    void resume_shouldForbidUserBFromResumingUserAsBlock() throws Exception {
        FocusBlock paused = new FocusBlock();
        paused.setUserId(UUID.fromString(USER_A));
        paused.setWorkspaceId("personal");
        paused.setGoal("User A's work");
        paused.setStartAt(OffsetDateTime.now());
        paused.setEndAt(OffsetDateTime.now().plusHours(1));
        paused.setStatus(FocusStatus.PAUSED);
        when(focusRepo.findById(blockId)).thenReturn(Optional.of(paused));

        mockMvc.perform(patch("/api/v1/focus-blocks/" + blockId + "/resume"))
                .andExpect(status().isForbidden());
    }
}

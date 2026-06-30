package ch.fokusflow.notification.kafka;

import ch.fokusflow.notification.domain.Notification;
import ch.fokusflow.notification.domain.NotificationRepository;
import ch.fokusflow.notification.service.NotificationService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ConsumersTest {

    @Mock
    private NotificationService notificationService;

    @Mock
    private NotificationRepository notificationRepo;

    @InjectMocks
    private Consumers consumers;

    private static final String USER_ID  = "aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa";
    private static final String BLOCK_ID = "bbbbbbbb-bbbb-bbbb-bbbb-bbbbbbbbbbbb";
    private static final String EVENT_ID = "cccccccc-cccc-cccc-cccc-cccccccccccc";

    // ── focus.started ─────────────────────────────────────────────────────────

    @Test
    void handle_focusStarted_callsServiceAndPersistsNotification() throws Exception {
        String json = focusEventJson("focus.started");
        when(notificationRepo.save(any())).thenAnswer(inv -> inv.getArgument(0));

        consumers.handle(json, "focus.started");

        verify(notificationService).handleFocusStarted(any(FocusEventPayload.class));

        ArgumentCaptor<Notification> captor = ArgumentCaptor.forClass(Notification.class);
        verify(notificationRepo).save(captor.capture());
        assertThat(captor.getValue().getKind()).isEqualTo("FOCUS_BLOCK_STARTED");
        assertThat(captor.getValue().getStatus()).isEqualTo("SENT");
    }

    // ── focus.finished ────────────────────────────────────────────────────────

    @Test
    void handle_focusFinished_callsServiceAndPersistsNotification() throws Exception {
        String json = focusEventJson("focus.finished");
        when(notificationRepo.save(any())).thenAnswer(inv -> inv.getArgument(0));

        consumers.handle(json, "focus.finished");

        verify(notificationService).handleFocusFinished(any(FocusEventPayload.class));

        ArgumentCaptor<Notification> captor = ArgumentCaptor.forClass(Notification.class);
        verify(notificationRepo).save(captor.capture());
        assertThat(captor.getValue().getKind()).isEqualTo("FOCUS_BLOCK_FINISHED");
    }

    // ── preferences.updated ───────────────────────────────────────────────────

    @Test
    void handle_preferencesUpdated_noRepoInteraction() throws Exception {
        String json = focusEventJson("preferences.updated");

        consumers.handle(json, "preferences.updated");

        verify(notificationRepo, never()).save(any());
        verify(notificationService, never()).handleFocusStarted(any());
    }

    // ── Fehlerkanaele: ungültiges JSON ────────────────────────────────────────

    @Test
    void handle_invalidJson_throwsRuntimeExceptionForRetry() {
        // Malformed JSON causes the handler to bubble up RuntimeException
        // so that @RetryableTopic / DLT can take over
        assertThatThrownBy(() -> consumers.handle("not valid json {{{", "focus.started"))
                .isInstanceOf(RuntimeException.class);

        verify(notificationRepo, never()).save(any());
    }

    // ── Duplikate (Idempotenz) ────────────────────────────────────────────────

    @Test
    void handle_sameEventIdProcessedTwice_savesBothNotifications() throws Exception {
        // Current implementation has no eventId-based deduplication check
        String json = focusEventJson("focus.started");
        when(notificationRepo.save(any())).thenAnswer(inv -> inv.getArgument(0));

        consumers.handle(json, "focus.started");
        consumers.handle(json, "focus.started");

        verify(notificationRepo, times(2)).save(any(Notification.class));
    }

    // ── focus.missed ──────────────────────────────────────────────────────────

    @Test
    void handleFocusMissed_callsService() throws Exception {
        String json = "{\"type\":\"focus.missed\",\"userId\":\"" + USER_ID + "\",\"blockId\":\"" + BLOCK_ID + "\"}";

        consumers.handleFocusMissed(json, "focus.missed");

        verify(notificationService).handleFocusMissed(any());
    }

    @Test
    void handleFocusMissed_invalidJson_throwsRuntimeExceptionForRetry() {
        assertThatThrownBy(() -> consumers.handleFocusMissed("invalid json", "focus.missed"))
                .isInstanceOf(RuntimeException.class);
    }

    // ── focusblock.reminder ───────────────────────────────────────────────────

    @Test
    void handleFocusBlockReminder_callsService() throws Exception {
        String json = "{\"type\":\"focusblock.reminder\",\"userId\":\"" + USER_ID + "\"}";

        consumers.handleFocusBlockReminder(json, "focusblock.reminder");

        verify(notificationService).handleFocusBlockReminder(any());
    }

    // ── DLT-Handler ───────────────────────────────────────────────────────────

    @Test
    void deadLetter_doesNotThrow() {
        // DLT handler must never throw — it only logs
        consumers.deadLetter("raw payload", "focus.started-dlt");
        // No exception means pass
    }

    // ── Helper ────────────────────────────────────────────────────────────────

    private String focusEventJson(String type) {
        return String.format(
                "{\"type\":\"%s\",\"userId\":\"%s\",\"blockId\":\"%s\",\"eventId\":\"%s\"}",
                type, USER_ID, BLOCK_ID, EVENT_ID);
    }
}

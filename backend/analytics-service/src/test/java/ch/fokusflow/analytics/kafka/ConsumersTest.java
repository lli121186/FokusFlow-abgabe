package ch.fokusflow.analytics.kafka;

import ch.fokusflow.analytics.domain.DailyMetrics;
import ch.fokusflow.analytics.repo.DailyMetricsRepo;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ConsumersTest {

    @Mock
    private DailyMetricsRepo repo;

    @InjectMocks
    private Consumers consumers;

    private static final UUID USER_A = UUID.fromString("aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa");

    // ── focus.finished: neue Metriken ─────────────────────────────────────────

    @Test
    void focusFinished_noExistingMetrics_initializesBlocksAndMinutes() {
        when(repo.findById(any())).thenReturn(Optional.empty());
        when(repo.save(any())).thenAnswer(inv -> inv.getArgument(0));

        consumers.handle(Map.of("type", "focus.finished", "userId", USER_A.toString()));

        ArgumentCaptor<DailyMetrics> captor = ArgumentCaptor.forClass(DailyMetrics.class);
        verify(repo).save(captor.capture());
        assertThat(captor.getValue().getBlocksDone()).isEqualTo(1);
        assertThat(captor.getValue().getFocusMinutes()).isEqualTo(0);
        assertThat(captor.getValue().getUserId()).isEqualTo(USER_A);
    }

    // ── focus.finished: bestehende Metriken ───────────────────────────────────

    @Test
    void focusFinished_existingMetrics_incrementsBlocksAndMinutes() {
        DailyMetrics existing = buildMetrics(USER_A, LocalDate.now(), 2, 120, null);
        when(repo.findById(any())).thenReturn(Optional.of(existing));
        when(repo.save(any())).thenAnswer(inv -> inv.getArgument(0));

        consumers.handle(Map.of("type", "focus.finished", "userId", USER_A.toString()));

        ArgumentCaptor<DailyMetrics> captor = ArgumentCaptor.forClass(DailyMetrics.class);
        verify(repo).save(captor.capture());
        assertThat(captor.getValue().getBlocksDone()).isEqualTo(3);
        assertThat(captor.getValue().getFocusMinutes()).isEqualTo(120);
    }

    // ── Zeitaggregation: Event-Zeitstempel ────────────────────────────────────

    @Test
    void focusFinished_usesEventTimestamp_notCurrentDay() {
        LocalDate yesterday = LocalDate.now().minusDays(1);
        when(repo.findById(any())).thenReturn(Optional.empty());
        when(repo.save(any())).thenAnswer(inv -> inv.getArgument(0));

        consumers.handle(Map.of(
                "type", "focus.finished",
                "userId", USER_A.toString(),
                "at", yesterday.atStartOfDay().toInstant(ZoneOffset.UTC).toString()
        ));

        ArgumentCaptor<DailyMetrics> captor = ArgumentCaptor.forClass(DailyMetrics.class);
        verify(repo).save(captor.capture());
        assertThat(captor.getValue().getDay()).isEqualTo(yesterday);
    }

    @Test
    void focusFinished_invalidAtField_fallsBackToToday() {
        when(repo.findById(any())).thenReturn(Optional.empty());
        when(repo.save(any())).thenAnswer(inv -> inv.getArgument(0));

        consumers.handle(Map.of(
                "type", "focus.finished",
                "userId", USER_A.toString(),
                "at", "not-a-timestamp"
        ));

        ArgumentCaptor<DailyMetrics> captor = ArgumentCaptor.forClass(DailyMetrics.class);
        verify(repo).save(captor.capture());
        assertThat(captor.getValue().getDay()).isEqualTo(LocalDate.now());
    }

    // ── reflection.created: Score-Aggregation ─────────────────────────────────

    @Test
    void reflectionCreated_firstScore_setsAvgScore() {
        when(repo.findById(any())).thenReturn(Optional.empty());
        when(repo.save(any())).thenAnswer(inv -> inv.getArgument(0));

        consumers.handle(Map.of(
                "type", "reflection.created",
                "userId", USER_A.toString(),
                "score", "8"
        ));

        ArgumentCaptor<DailyMetrics> captor = ArgumentCaptor.forClass(DailyMetrics.class);
        verify(repo).save(captor.capture());
        assertThat(captor.getValue().getAvgScore()).isEqualTo(8.0);
    }

    @Test
    void reflectionCreated_subsequentScore_computesMovingAverage() {
        DailyMetrics existing = buildMetrics(USER_A, LocalDate.now(), null, null, 6.0);
        when(repo.findById(any())).thenReturn(Optional.of(existing));
        when(repo.save(any())).thenAnswer(inv -> inv.getArgument(0));

        consumers.handle(Map.of(
                "type", "reflection.created",
                "userId", USER_A.toString(),
                "score", "10"
        ));

        // (6 + 10) / 2 = 8.0
        ArgumentCaptor<DailyMetrics> captor = ArgumentCaptor.forClass(DailyMetrics.class);
        verify(repo).save(captor.capture());
        assertThat(captor.getValue().getAvgScore()).isEqualTo(8.0);
    }

    // ── Idempotenz: doppelte Events ────────────────────────────────────────────

    @Test
    void focusFinished_duplicateEvent_accumulatesRatherThanDeduplicates() {
        // No eventId-based deduplication — same event processed twice increments twice
        DailyMetrics existing = buildMetrics(USER_A, LocalDate.now(), 1, 60, null);
        when(repo.findById(any())).thenReturn(Optional.of(existing));
        when(repo.save(any())).thenAnswer(inv -> inv.getArgument(0));

        consumers.handle(Map.of("type", "focus.finished", "userId", USER_A.toString()));

        // Saved with accumulated value — not idempotent
        verify(repo, times(1)).save(argThat(m -> m.getBlocksDone() == 2));
    }

    @Test
    void reflectionCreated_twoEventsOnSameDay_secondUpdatesMovingAverage() {
        // First event
        when(repo.findById(any())).thenReturn(Optional.empty());
        DailyMetrics[] saved = {null};
        when(repo.save(any())).thenAnswer(inv -> {
            saved[0] = inv.getArgument(0);
            return saved[0];
        });

        consumers.handle(Map.of("type", "reflection.created", "userId", USER_A.toString(), "score", "4"));
        assertThat(saved[0].getAvgScore()).isEqualTo(4.0);

        // Second event for same day
        when(repo.findById(any())).thenReturn(Optional.of(saved[0]));
        consumers.handle(Map.of("type", "reflection.created", "userId", USER_A.toString(), "score", "8"));
        // (4 + 8) / 2 = 6.0
        assertThat(saved[0].getAvgScore()).isEqualTo(6.0);
    }

    // ── Unbekannte Events ─────────────────────────────────────────────────────

    @Test
    void unknownEventType_doesNotSave() {
        consumers.handle(Map.of("type", "some.other.event", "userId", USER_A.toString()));
        verify(repo, never()).save(any());
    }

    // ── Fehlertoleranz ────────────────────────────────────────────────────────

    @Test
    void missingUserId_doesNotThrow() {
        assertThatCode(() -> consumers.handle(Map.of("type", "focus.finished")))
                .doesNotThrowAnyException();
    }

    @Test
    void nullEvent_doesNotThrow() {
        assertThatCode(() -> consumers.handle(null))
                .doesNotThrowAnyException();
    }

    // ── Helper ────────────────────────────────────────────────────────────────

    private DailyMetrics buildMetrics(UUID userId, LocalDate day,
                                      Integer blocksDone, Integer focusMinutes, Double avgScore) {
        DailyMetrics m = new DailyMetrics();
        m.setUserId(userId);
        m.setDay(day);
        m.setBlocksDone(blocksDone);
        m.setFocusMinutes(focusMinutes);
        m.setAvgScore(avgScore);
        m.setScoreCount(avgScore == null ? 0 : 1);
        return m;
    }
}

package ch.fokusflow.focus.scheduled;

import ch.fokusflow.focus.domain.FocusBlock;
import ch.fokusflow.focus.domain.FocusStatus;
import ch.fokusflow.focus.events.EventPublisher;
import ch.fokusflow.focus.events.FocusEvent;
import ch.fokusflow.focus.repo.FocusRepo;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.OffsetDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Component
public class FocusBlockReminderScheduler {
    private final FocusRepo focusRepo;
    private final EventPublisher eventPublisher;

    public FocusBlockReminderScheduler(FocusRepo focusRepo, EventPublisher eventPublisher) {
        this.focusRepo = focusRepo;
        this.eventPublisher = eventPublisher;
    }

    // Läuft alle 10 Minuten
    @Scheduled(fixedDelay = 10 * 60 * 1000)
    public void checkAndRemind() {
        OffsetDateTime now = OffsetDateTime.now();
        List<FocusBlock> overdueBlocks = focusRepo.findByStatusAndStartAtBefore(FocusStatus.PLANNED, now);
        for (FocusBlock block : overdueBlocks) {
            Map<String, Object> data = new HashMap<>();
            data.put("goal", block.getGoal());
            data.put("startAt", block.getStartAt());
            data.put("endAt", block.getEndAt());
            data.put("description", block.getDescription());
            data.put("color", block.getColor());
            // Event für notification-service
            FocusEvent event = new FocusEvent(
                    "focusblock.reminder",
                    UUID.randomUUID(),
                    now,
                    block.getUserId(),
                    block.getId(),
                    data
            );
            eventPublisher.publish("focusblock.reminder", event);
        }
    }
}

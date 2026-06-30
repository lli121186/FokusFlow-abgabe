package ch.fokusflow.focus.scheduled;

import ch.fokusflow.focus.domain.FocusBlock;
import ch.fokusflow.focus.domain.FocusStatus;
import ch.fokusflow.focus.events.EventPublisher;
import ch.fokusflow.focus.events.FocusEvent;
import ch.fokusflow.focus.repo.FocusRepo;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.OffsetDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Scheduler to mark focus blocks as MISSED and send notifications.
 * Runs every 5 minutes to check for blocks that have passed their end_at time.
 */
@Component
public class MissedFocusBlockScheduler {
    private static final Logger log = LoggerFactory.getLogger(MissedFocusBlockScheduler.class);
    
    private final FocusRepo focusRepo;
    private final EventPublisher eventPublisher;

    public MissedFocusBlockScheduler(FocusRepo focusRepo, EventPublisher eventPublisher) {
        this.focusRepo = focusRepo;
        this.eventPublisher = eventPublisher;
    }

    // Runs every 5 minutes
    @Scheduled(fixedDelay = 5 * 60 * 1000)
    public void checkMissedBlocks() {
        OffsetDateTime now = OffsetDateTime.now();
        
        // Find blocks that are PLANNED or STARTED but have passed their end_at time
        List<FocusBlock> plannedOverdue = focusRepo.findByStatusAndEndAtBefore(FocusStatus.PLANNED, now);
        List<FocusBlock> startedOverdue = focusRepo.findByStatusAndEndAtBefore(FocusStatus.STARTED, now);

        int missedCount = 0;

        for (FocusBlock block : plannedOverdue) {
            block.setStatus(FocusStatus.MISSED);
            focusRepo.save(block);
            sendMissedNotification(block, now);
            missedCount++;
        }

        for (FocusBlock block : startedOverdue) {
            block.setStatus(FocusStatus.MISSED);
            focusRepo.save(block);
            sendMissedNotification(block, now);
            missedCount++;
        }
        
        if (missedCount > 0) {
            log.info("[MissedFocusBlockScheduler] Marked {} blocks as MISSED", missedCount);
        }
    }
    
    private void sendMissedNotification(FocusBlock block, OffsetDateTime now) {
        Map<String, Object> data = new HashMap<>();
        data.put("goal", block.getGoal());
        data.put("startAt", block.getStartAt());
        data.put("endAt", block.getEndAt());
        if (block.getDescription() != null) {
            data.put("description", block.getDescription());
        }
        if (block.getColor() != null) {
            data.put("color", block.getColor());
        }
        
        // Publish event for notification service
        FocusEvent event = new FocusEvent(
                "focus.missed",
                UUID.randomUUID(),
                now,
                block.getUserId(),
                block.getId(),
                data
        );
        
        eventPublisher.publish("focus.missed", event);
        log.info("[MissedFocusBlockScheduler] Sent notification for missed block {} (user {})", 
                 block.getId(), block.getUserId());
    }
}

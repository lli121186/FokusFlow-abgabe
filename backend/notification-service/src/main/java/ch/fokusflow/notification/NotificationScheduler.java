package ch.fokusflow.notification;

import ch.fokusflow.notification.domain.Notification;
import ch.fokusflow.notification.domain.NotificationPreferences;
import ch.fokusflow.notification.domain.NotificationPreferencesRepository;
import ch.fokusflow.notification.domain.NotificationRepository;
import ch.fokusflow.notification.service.EmailService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.util.List;

@Component
public class NotificationScheduler {

    private static final Logger log = LoggerFactory.getLogger(NotificationScheduler.class);

    private final NotificationRepository notificationRepo;
    private final NotificationPreferencesRepository prefsRepo;
    private final EmailService emailService;

    public NotificationScheduler(NotificationRepository notificationRepo,
                                  NotificationPreferencesRepository prefsRepo,
                                  EmailService emailService) {
        this.notificationRepo = notificationRepo;
        this.prefsRepo = prefsRepo;
        this.emailService = emailService;
    }

    @Scheduled(fixedDelay = 10_000)
    @Transactional
    public void processDueNotifications() {
        List<Notification> due = notificationRepo.findDueNotifications(OffsetDateTime.now());
        for (Notification notification : due) {
            try {
                NotificationPreferences prefs = prefsRepo.findByUserId(notification.getUserId())
                    .orElse(null);

                if (prefs != null && prefs.isInDoNotDisturb(LocalTime.now())) {
                    // Reschedule to after DND window
                    if (prefs.getDndEnd() != null) {
                        OffsetDateTime nextTime = OffsetDateTime.now()
                            .withHour(prefs.getDndEnd().getHour())
                            .withMinute(prefs.getDndEnd().getMinute())
                            .withSecond(0);
                        if (nextTime.isBefore(OffsetDateTime.now())) nextTime = nextTime.plusDays(1);
                        notification.setScheduledAt(nextTime);
                        notificationRepo.save(notification);
                    }
                    continue;
                }

                if (prefs == null || prefs.isEmailEnabled()) {
                    String subject = buildSubject(notification);
                    String body = buildBody(notification);
                    // Email sending is best-effort; actual address comes from payload
                    Object emailObj = notification.getPayload() != null ? notification.getPayload().get("email") : null;
                    if (emailObj != null) {
                        emailService.sendSimpleEmail(emailObj.toString(), subject, body);
                    }
                }

                notification.setStatus("SENT");
                notification.setSentAt(OffsetDateTime.now());
                notification.setAttemptCount(notification.getAttemptCount() + 1);

            } catch (Exception e) {
                log.error("Failed to send notification {}: {}", notification.getId(), e.getMessage());
                notification.setStatus("FAILED");
                notification.setErrorMessage(e.getMessage());
                notification.setAttemptCount(notification.getAttemptCount() + 1);
            }
            notificationRepo.save(notification);
        }
    }

    private String buildSubject(Notification n) {
        return switch (n.getKind()) {
            case "FOCUS_BLOCK_MISSED" -> "Fokusblock verpasst";
            case "REFLECTION_DUE" -> "Zeit für deine Reflexion";
            default -> "FokusFlow Benachrichtigung";
        };
    }

    private String buildBody(Notification n) {
        if (n.getPayload() == null) return "Neue Benachrichtigung von FokusFlow.";
        Object goal = n.getPayload().get("goal");
        return goal != null
            ? "Dein Fokusblock \"" + goal + "\" hat eine Benachrichtigung ausgelöst."
            : "Neue Benachrichtigung von FokusFlow.";
    }
}

package ch.fokusflow.notification.service;

import ch.fokusflow.notification.kafka.FocusEventPayload;
import ch.fokusflow.notification.domain.NotificationPreferences;
import ch.fokusflow.notification.domain.NotificationPreferencesRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;

import java.nio.charset.StandardCharsets;
import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.Date;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.*;

@Service
public class NotificationService {
    private final EmailService emailService;
    private final SmsService smsService;
    private final FcmService fcmService;
    private final NotificationPreferencesRepository preferencesRepository;
    private final RestTemplate restTemplate;
    private final ScheduledExecutorService scheduler;
    private final Map<UUID, CheckupTask> activeCheckups;
    
    @Value("${fokusflow.services.auth-service}")
    private String authServiceUrl;
    
    @Value("${fokusflow.services.focus-service}")
    private String focusServiceUrl;

    @Value("${jwt.secret:${JWT_SECRET:dev-secret-change-me-dev-secret-change-me}}")
    private String jwtSecret;
    
    public NotificationService(EmailService emailService, SmsService smsService, FcmService fcmService,
                               NotificationPreferencesRepository preferencesRepository) {
        this.emailService = emailService;
        this.smsService = smsService;
        this.fcmService = fcmService;
        this.preferencesRepository = preferencesRepository;
        this.restTemplate = new RestTemplate();
        this.scheduler = Executors.newScheduledThreadPool(10);
        this.activeCheckups = new ConcurrentHashMap<>();
    }
    
    public void handleFocusStarted(FocusEventPayload event) {
        try {
            String userId = event.userId() != null ? event.userId().toString() : null;
            String blockId = event.blockId() != null ? event.blockId().toString() : null;
            
            Map<String, Object> preferences = getUserPreferences(userId);
            boolean emailEnabled = preferences != null && isNotificationEnabled(preferences, "email");
            boolean smsEnabled = preferences != null && isNotificationEnabled(preferences, "sms");
            boolean pushEnabled = preferences != null && isNotificationEnabled(preferences, "push");
            
            if (!emailEnabled && !smsEnabled && !pushEnabled) {
                return;
            }
            
            // Hole User-Email
            String userEmail = getUserEmail(userId);
            
            // Hole FocusBlock Details
            Map<String, Object> focusBlock = getFocusBlock(userId, blockId);
            if (focusBlock == null) {
                System.err.println("[NotificationService] Focus block not found: " + blockId);
                return;
            }
            
            String goal = (String) focusBlock.get("goal");
            String startAtStr = (String) focusBlock.get("startAt");
            String endAtStr = (String) focusBlock.get("endAt");
            
            OffsetDateTime startAt = OffsetDateTime.parse(startAtStr);
            OffsetDateTime endAt = OffsetDateTime.parse(endAtStr);
            
            String subject = "🚀 Fokusblock gestartet: " + goal;
            String body = String.format(
                "Hallo!\n\n" +
                "Dein Fokusblock wurde gestartet:\n\n" +
                "📋 Ziel: %s\n" +
                "🕐 Start: %s\n" +
                "🕑 Ende: %s\n\n" +
                "Viel Erfolg!\n\n" +
                "Mit freundlichen Grüßen,\n" +
                "Dein FokusFlow Team",
                goal,
                formatTime(startAtStr),
                formatTime(endAtStr)
            );
            
            if (emailEnabled && userEmail != null) {
                emailService.sendSimpleEmail(userEmail, subject, body);
            }
            
            if (smsEnabled && smsService.isEnabled()) {
                String phoneNumber = getUserPhoneNumber(userId);
                if (phoneNumber != null) {
                    smsService.sendFocusStartSms(phoneNumber, goal, formatTime(startAtStr), formatTime(endAtStr));
                }
            }

            if (pushEnabled && userId != null) {
                sendPush(UUID.fromString(userId), "Focus gestartet", body, Map.of(
                    "type", "focus.started",
                    "blockId", blockId != null ? blockId : "",
                    "goal", goal != null ? goal : "",
                    "startAt", startAtStr != null ? startAtStr : "",
                    "endAt", endAtStr != null ? endAtStr : ""
                ));
            }
            
            if (focusBlock != null && startAt != null && endAt != null) {
                scheduleCheckup(userId, blockId, userEmail, goal, startAt, endAt, preferences);
            }
            
        } catch (Exception e) {
            System.err.println("[NotificationService] Error handling focus started: " + e.getMessage());
            e.printStackTrace();
        }
    }
    
    public void handleFocusFinished(FocusEventPayload event) {
        try {
            String blockId = event.blockId() != null ? event.blockId().toString() : null;
            
            UUID blockUuid = UUID.fromString(blockId);
            CheckupTask task = activeCheckups.remove(blockUuid);
            if (task != null) {
                task.future.cancel(false);
            }
            
        } catch (Exception e) {
            System.err.println("[NotificationService] Error handling focus finished: " + e.getMessage());
        }
    }
    
    private void scheduleCheckup(String userId, String blockId, String userEmail, String goal, OffsetDateTime startAt, OffsetDateTime endAt, Map<String, Object> preferences) {
        try {
            // Berechne Checkup-Zeit (Mitte zwischen Start und Ende)
            long totalSeconds = ChronoUnit.SECONDS.between(startAt, endAt);
            OffsetDateTime checkupTime = startAt.plusSeconds(totalSeconds / 2);
            
            // Berechne Delay bis Checkup
            long delaySeconds = ChronoUnit.SECONDS.between(OffsetDateTime.now(), checkupTime);
            
            if (delaySeconds > 0) {
                UUID blockUuid = UUID.fromString(blockId);
                var future = scheduler.schedule(
                    () -> sendCheckupNotifications(userId, userEmail, goal, checkupTime, preferences),
                    delaySeconds,
                    TimeUnit.SECONDS
                );
                
                activeCheckups.put(blockUuid, new CheckupTask(future));
            }
            
        } catch (Exception e) {
            System.err.println("[NotificationService] Error scheduling checkup: " + e.getMessage());
        }
    }
    
    private void sendCheckupNotifications(String userId, String userEmail, String goal, OffsetDateTime checkupTime, Map<String, Object> preferences) {
        try {
            boolean emailEnabled = preferences != null && isNotificationEnabled(preferences, "email");
            boolean smsEnabled = preferences != null && isNotificationEnabled(preferences, "sms");
            boolean pushEnabled = preferences != null && isNotificationEnabled(preferences, "push");
            if (!emailEnabled && !smsEnabled && !pushEnabled) {
                return;
            }
            
            String subject = "⏰ Checkup-Zeit: " + goal;
            String body = String.format(
                "Hallo!\n\n" +
                "Es ist Checkup-Zeit für deinen Fokusblock:\n\n" +
                "📋 Ziel: %s\n" +
                "🕐 Checkup: %s\n\n" +
                "Fragen für dich:\n" +
                "✅ Bist du noch auf Kurs?\n" +
                "✅ Brauchst du eine Anpassung deiner Strategie?\n" +
                "✅ Was hast du bisher erreicht?\n\n" +
                "Weiter so!\n\n" +
                "Mit freundlichen Grüßen,\n" +
                "Dein FokusFlow Team",
                goal,
                formatTime(checkupTime.toString())
            );
            
            if (emailEnabled && userEmail != null) {
                emailService.sendSimpleEmail(userEmail, subject, body);
            }
            
            if (smsEnabled && smsService.isEnabled()) {
                String phoneNumber = getUserPhoneNumber(userId);
                if (phoneNumber != null) {
                    smsService.sendCheckupSms(phoneNumber, goal, formatTime(checkupTime.toString()));
                }
            }

            if (pushEnabled && userId != null) {
                sendPush(UUID.fromString(userId), "Checkup-Zeit", body, Map.of(
                    "type", "focus.checkup",
                    "goal", goal != null ? goal : "",
                    "checkupAt", checkupTime.toString()
                ));
            }
            
        } catch (Exception e) {
            System.err.println("[NotificationService] Error sending checkup notifications: " + e.getMessage());
        }
    }
    
    private String getUserEmail(String userId) {
        try {
            String url = authServiceUrl + "/auth/users/" + userId;
            Map<String, Object> response = getWithServiceJwt(url, userId);
            return response != null ? (String) response.get("email") : null;
        } catch (Exception e) {
            System.err.println("[NotificationService] Error fetching user email: " + e.getMessage());
            return null;
        }
    }
    
    private Map<String, Object> getUserPreferences(String userId) {
        try {
            NotificationPreferences prefs = preferencesRepository.findByUserId(UUID.fromString(userId))
                    .orElseGet(() -> {
                        NotificationPreferences defaults = new NotificationPreferences();
                        defaults.setUserId(UUID.fromString(userId));
                        return defaults;
                    });
            return Map.of("notifications", Map.of(
                    "email", prefs.isEmailEnabled(),
                    "sms", prefs.isSmsEnabled(),
                    "push", prefs.isPushEnabled()
            ));
        } catch (Exception e) {
            System.err.println("[NotificationService] Error fetching user preferences: " + e.getMessage());
            return null;
        }
    }
    
    private boolean isNotificationEnabled(Map<String, Object> preferences, String channel) {
        try {
            Object notificationsObj = preferences.get("notifications");
            if (notificationsObj instanceof Map) {
                Map<String, Object> notifications = (Map<String, Object>) notificationsObj;
                Object channelValue = notifications.get(channel);
                if (channelValue instanceof Boolean) {
                    return (Boolean) channelValue;
                }
            }
            return false;
        } catch (Exception e) {
            System.err.println("[NotificationService] Error checking notification setting for " + channel + ": " + e.getMessage());
            return false;
        }
    }
    
    private String getUserPhoneNumber(String userId) {
        try {
            String url = authServiceUrl + "/auth/users/" + userId;
            Map<String, Object> response = getWithServiceJwt(url, userId);
            return response != null ? (String) response.get("phoneNumber") : null;
        } catch (Exception e) {
            System.err.println("[NotificationService] Error fetching user phone number: " + e.getMessage());
            return null;
        }
    }
    
    private Map<String, Object> getFocusBlock(String userId, String blockId) {
        try {
            String url = focusServiceUrl + "/api/v1/focus-blocks/" + blockId;
            return getWithServiceJwt(url, userId);
        } catch (Exception e) {
            System.err.println("[NotificationService] Error fetching focus block: " + e.getMessage());
            return null;
        }
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> getWithServiceJwt(String url, String userId) {
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(createServiceJwt(userId));
        return restTemplate.exchange(url, HttpMethod.GET, new HttpEntity<>(headers), Map.class).getBody();
    }

    private String createServiceJwt(String userId) {
        Date now = new Date();
        Date expires = new Date(now.getTime() + TimeUnit.MINUTES.toMillis(5));
        return Jwts.builder()
                .setSubject(userId)
                .claim("role", "SERVICE")
                .setIssuedAt(now)
                .setExpiration(expires)
                .signWith(Keys.hmacShaKeyFor(jwtSecret.getBytes(StandardCharsets.UTF_8)))
                .compact();
    }
    
    private String formatTime(String isoTime) {
        try {
            OffsetDateTime dt = OffsetDateTime.parse(isoTime);
            return dt.format(DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm"));
        } catch (Exception e) {
            return isoTime;
        }
    }
    
    public void handleFocusBlockReminder(Map<String, Object> event) {
        try {
            String userId = (String) event.get("userId");
            String blockId = (String) event.get("blockId");
            Map<String, Object> data = (Map<String, Object>) event.get("data");
            String goal = data != null ? (String) data.get("goal") : null;
            String startAtStr = data != null ? String.valueOf(data.get("startAt")) : null;
            String endAtStr = data != null ? String.valueOf(data.get("endAt")) : null;

            Map<String, Object> preferences = getUserPreferences(userId);
            boolean emailEnabled = preferences != null && isNotificationEnabled(preferences, "email");
            boolean smsEnabled = preferences != null && isNotificationEnabled(preferences, "sms");
            boolean pushEnabled = preferences != null && isNotificationEnabled(preferences, "push");
            if (!emailEnabled && !smsEnabled && !pushEnabled) {
                return;
            }

            String userEmail = getUserEmail(userId);
            
            String subject = "⏰ Erinnerung: Fokusblock nicht gestartet";
            String body = String.format(
                "Hallo!\n\n" +
                "Du hast einen geplanten Fokusblock noch nicht gestartet.\n\n" +
                "📋 Ziel: %s\n" +
                "🕐 Geplanter Start: %s\n" +
                "🕑 Geplantes Ende: %s\n\n" +
                "Bitte starte deinen Fokusblock oder passe deine Planung an.\n\n" +
                "Viele Grüße,\n" +
                "Dein FokusFlow Team",
                goal != null ? goal : "(kein Ziel)",
                startAtStr != null ? formatTime(startAtStr) : "-",
                endAtStr != null ? formatTime(endAtStr) : "-"
            );

            if (emailEnabled && userEmail != null) {
                emailService.sendSimpleEmail(userEmail, subject, body);
            }
            
            if (smsEnabled && smsService.isEnabled()) {
                String phoneNumber = getUserPhoneNumber(userId);
                if (phoneNumber != null) {
                    smsService.sendReminderSms(phoneNumber, goal);
                }
            }

            if (pushEnabled && userId != null) {
                sendPush(UUID.fromString(userId), "Fokusblock Erinnerung", body, Map.of(
                    "type", "focus.reminder",
                    "blockId", blockId != null ? blockId : "",
                    "goal", goal != null ? goal : "",
                    "startAt", startAtStr != null ? startAtStr : "",
                    "endAt", endAtStr != null ? endAtStr : ""
                ));
            }
        } catch (Exception e) {
            System.err.println("[NotificationService] Error handling focusblock.reminder: " + e.getMessage());
            e.printStackTrace();
        }
    }

    public void handleFocusMissed(Map<String, Object> event) {
        try {
            String userId = (String) event.get("userId");
            String blockId = (String) event.get("blockId");
            Map<String, Object> data = (Map<String, Object>) event.get("data");
            String goal = data != null ? (String) data.get("goal") : null;
            String startAtStr = data != null ? String.valueOf(data.get("startAt")) : null;
            String endAtStr = data != null ? String.valueOf(data.get("endAt")) : null;

            Map<String, Object> preferences = getUserPreferences(userId);
            boolean emailEnabled = preferences != null && isNotificationEnabled(preferences, "email");
            boolean smsEnabled = preferences != null && isNotificationEnabled(preferences, "sms");
            boolean pushEnabled = preferences != null && isNotificationEnabled(preferences, "push");

            if (!emailEnabled && !smsEnabled && !pushEnabled) {
                return;
            }

            String userEmail = getUserEmail(userId);

            String subject = "⚠️ Fokusblock verpasst";
            String body = String.format(
                "Hallo!\n\n" +
                "Ein geplanter Fokusblock wurde verpasst.\n\n" +
                "📋 Ziel: %s\n" +
                "🕐 Geplanter Start: %s\n" +
                "🕑 Geplantes Ende: %s\n\n" +
                "Starte einen neuen Block oder passe deine Planung an.\n\n" +
                "Viele Grüße,\n" +
                "Dein FokusFlow Team",
                goal != null ? goal : "(kein Ziel)",
                startAtStr != null ? formatTime(startAtStr) : "-",
                endAtStr != null ? formatTime(endAtStr) : "-"
            );

            if (emailEnabled && userEmail != null) {
                emailService.sendSimpleEmail(userEmail, subject, body);
            }

            if (smsEnabled && smsService.isEnabled()) {
                String phoneNumber = getUserPhoneNumber(userId);
                if (phoneNumber != null) {
                    smsService.sendReminderSms(phoneNumber, goal);
                }
            }

            if (pushEnabled && userId != null) {
                sendPush(UUID.fromString(userId), "Fokusblock verpasst", body, Map.of(
                    "type", "focus.missed",
                    "blockId", blockId != null ? blockId : "",
                    "goal", goal != null ? goal : "",
                    "startAt", startAtStr != null ? startAtStr : "",
                    "endAt", endAtStr != null ? endAtStr : ""
                ));
            }
        } catch (Exception e) {
            System.err.println("[NotificationService] Error handling focus.missed: " + e.getMessage());
            e.printStackTrace();
        }
    }

    private void sendPush(UUID userId, String title, String body, Map<String, String> data) {
        try {
            fcmService.sendToUser(userId, title, body, data);
        } catch (Exception ex) {
            System.err.println("[NotificationService] Failed to send push: " + ex.getMessage());
        }
    }
    
    private record CheckupTask(java.util.concurrent.ScheduledFuture<?> future) {}
}

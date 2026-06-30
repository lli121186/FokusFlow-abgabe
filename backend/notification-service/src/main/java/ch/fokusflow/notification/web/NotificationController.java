package ch.fokusflow.notification.web;

import ch.fokusflow.notification.domain.NotificationRepository;
import ch.fokusflow.notification.service.EmailService;
import ch.fokusflow.notification.service.SmsService;
import ch.fokusflow.notification.service.FcmService;
import ch.fokusflow.notification.web.dto.FcmTokenRequest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import java.time.OffsetDateTime;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/notifications")
public class NotificationController {
    private final EmailService emailService;
    private final SmsService smsService;
    private final FcmService fcmService;
    private final NotificationRepository notificationRepo;

    @Value("${fokusflow.mail.test-recipient}")
    private String testRecipient;

    @Value("${fokusflow.sms.test-number:}")
    private String testPhoneNumber;

    @Value("${fokusflow.notifications.test-endpoints-enabled:false}")
    private boolean testEndpointsEnabled;

    public NotificationController(EmailService emailService, SmsService smsService, FcmService fcmService,
                                   NotificationRepository notificationRepo) {
        this.emailService = emailService;
        this.smsService = smsService;
        this.fcmService = fcmService;
        this.notificationRepo = notificationRepo;
    }

    @GetMapping
    public ResponseEntity<?> getMyNotifications(Authentication auth) {
        if (auth == null) return ResponseEntity.status(401).build();
        UUID userId = UUID.fromString(auth.getName());
        return ResponseEntity.ok(notificationRepo.findByUserIdOrderByCreatedAtDesc(userId));
    }
    
    @PostMapping("/send")
    public Map<String, Object> send(@RequestBody Map<String, Object> payload) {
        return Map.of("status", "queued", "payload", payload);
    }
    
    @PostMapping("/test-email")
    public ResponseEntity<Map<String, String>> sendTestEmail(@RequestBody(required = false) Map<String, String> body,
                                                             Authentication auth) {
        requireAdminTestAccess(auth);
        try {
            String recipient = (body != null && body.containsKey("email")) 
                ? body.get("email") 
                : testRecipient;
            
            emailService.sendTestEmail(recipient);
            
            return ResponseEntity.ok(Map.of(
                "status", "success",
                "message", "Test-Email wurde gesendet an: " + recipient
            ));
        } catch (Exception e) {
            return ResponseEntity.status(500).body(Map.of(
                "status", "error",
                "message", "Fehler beim Senden: " + e.getMessage()
            ));
        }
    }
    
    @PostMapping("/test-sms")
    public ResponseEntity<Map<String, String>> sendTestSms(@RequestBody(required = false) Map<String, String> body,
                                                           Authentication auth) {
        requireAdminTestAccess(auth);
        try {
            if (!smsService.isEnabled()) {
                return ResponseEntity.ok(Map.of(
                    "status", "disabled",
                    "message", "SMS-Service ist nicht aktiviert. Konfiguriere AWS SNS Credentials."
                ));
            }
            
            String phoneNumber = (body != null && body.containsKey("phoneNumber")) 
                ? body.get("phoneNumber") 
                : testPhoneNumber;
            
            if (phoneNumber == null || phoneNumber.isEmpty()) {
                return ResponseEntity.badRequest().body(Map.of(
                    "status", "error",
                    "message", "Keine Telefonnummer angegeben"
                ));
            }
            
            smsService.sendTestSms(phoneNumber);
            
            return ResponseEntity.ok(Map.of(
                "status", "success",
                "message", "Test-SMS wurde gesendet an: " + phoneNumber
            ));
        } catch (Exception e) {
            return ResponseEntity.status(500).body(Map.of(
                "status", "error",
                "message", "Fehler beim Senden: " + e.getMessage()
            ));
        }
    }

    @PostMapping("/fcm-token")
    public ResponseEntity<Map<String, String>> registerFcmToken(@RequestBody FcmTokenRequest request, Authentication auth) {
        if (auth == null || auth.getName() == null) {
            return ResponseEntity.status(401).body(Map.of("status", "error", "message", "Unauthorized"));
        }
        String token = request != null ? request.resolvedToken() : null;
        if (token == null || token.isBlank()) {
            return ResponseEntity.badRequest().body(Map.of("status", "error", "message", "token ist erforderlich"));
        }
        UUID authenticatedUserId = UUID.fromString(auth.getName());
        if (request.userId() != null && !authenticatedUserId.equals(request.userId())) {
            return ResponseEntity.status(403).body(Map.of("status", "error", "message", "userId passt nicht zum angemeldeten Benutzer"));
        }
        fcmService.registerToken(authenticatedUserId, token);
        return ResponseEntity.ok(Map.of("status", "ok", "message", "Token registriert"));
    }

    @DeleteMapping("/fcm-token")
    public ResponseEntity<Map<String, String>> unregisterFcmToken(@RequestBody FcmTokenRequest request, Authentication auth) {
        if (auth == null || auth.getName() == null) {
            return ResponseEntity.status(401).body(Map.of("status", "error", "message", "Unauthorized"));
        }
        String token = request != null ? request.resolvedToken() : null;
        if (token == null || token.isBlank()) {
            return ResponseEntity.badRequest().body(Map.of("status", "error", "message", "token ist erforderlich"));
        }
        UUID authenticatedUserId = UUID.fromString(auth.getName());
        if (request.userId() != null && !authenticatedUserId.equals(request.userId())) {
            return ResponseEntity.status(403).body(Map.of("status", "error", "message", "userId passt nicht zum angemeldeten Benutzer"));
        }
        fcmService.unregisterToken(authenticatedUserId, token);
        return ResponseEntity.ok(Map.of("status", "ok", "message", "Token entfernt"));
    }

    @PutMapping("/{id}/read")
    public ResponseEntity<ch.fokusflow.notification.domain.Notification> markAsRead(@PathVariable UUID id, Authentication auth) {
        if (auth == null || auth.getName() == null) {
            return ResponseEntity.status(401).build();
        }
        UUID userId = UUID.fromString(auth.getName());
        var notification = notificationRepo.findByIdAndUserId(id, userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Notification not found"));
        notification.setStatus("READ");
        if (notification.getSentAt() == null) {
            notification.setSentAt(OffsetDateTime.now());
        }
        return ResponseEntity.ok(notificationRepo.save(notification));
    }
    
    @GetMapping("/status")
    public ResponseEntity<Map<String, Object>> getStatus(Authentication auth) {
        if (auth == null || auth.getName() == null) {
            return ResponseEntity.status(401).build();
        }
        return ResponseEntity.ok(Map.of(
            "email", Map.of(
                "enabled", true
            ),
            "sms", Map.of(
                "enabled", smsService.isEnabled()
            )
        ));
    }
    
    @PostMapping("/simulate-kafka-event")
    public ResponseEntity<Map<String, String>> simulateKafkaEvent(@RequestBody Map<String, Object> event) {
        if (!testEndpointsEnabled) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).build();
        }
        try {
            String eventType = (String) event.get("type");
            
            return ResponseEntity.ok(Map.of(
                "status", "success",
                "message", "Kafka Event simulation würde normalerweise über Kafka gesendet werden.",
                "info", "Verwende stattdessen die Kafka-Producer API oder sende direkt über focus-service"
            ));
        } catch (Exception e) {
            return ResponseEntity.status(500).body(Map.of(
                "status", "error",
                "message", e.getMessage()
            ));
        }
    }

    private void requireAdminTestAccess(Authentication auth) {
        if (!testEndpointsEnabled) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Test endpoint disabled");
        }
        if (auth == null || auth.getAuthorities().stream().noneMatch(a -> "ROLE_ADMIN".equals(a.getAuthority()))) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Admin role required");
        }
    }
}

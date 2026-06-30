package ch.fokusflow.notification.web;

import ch.fokusflow.notification.domain.NotificationPreferences;
import ch.fokusflow.notification.domain.NotificationPreferencesRepository;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.time.LocalTime;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/notification-preferences")
public class NotificationPreferencesController {

    private final NotificationPreferencesRepository repo;

    public NotificationPreferencesController(NotificationPreferencesRepository repo) {
        this.repo = repo;
    }

    @GetMapping
    public ResponseEntity<NotificationPreferences> get(Authentication auth) {
        if (auth == null) return ResponseEntity.status(401).build();
        UUID userId = UUID.fromString(auth.getName());
        NotificationPreferences prefs = repo.findByUserId(userId)
            .orElseGet(() -> defaultPreferences(userId));
        return ResponseEntity.ok(prefs);
    }

    @PutMapping
    public ResponseEntity<NotificationPreferences> update(@RequestBody Map<String, Object> body, Authentication auth) {
        if (auth == null) return ResponseEntity.status(401).build();
        UUID userId = UUID.fromString(auth.getName());
        NotificationPreferences prefs = repo.findByUserId(userId)
            .orElseGet(() -> defaultPreferences(userId));
        if (body.containsKey("emailEnabled")) prefs.setEmailEnabled(Boolean.parseBoolean(String.valueOf(body.get("emailEnabled"))));
        if (body.containsKey("pushEnabled")) prefs.setPushEnabled(Boolean.parseBoolean(String.valueOf(body.get("pushEnabled"))));
        if (body.containsKey("smsEnabled")) prefs.setSmsEnabled(Boolean.parseBoolean(String.valueOf(body.get("smsEnabled"))));
        if (body.containsKey("dndStart") && body.get("dndStart") != null) {
            try { prefs.setDndStart(LocalTime.parse(String.valueOf(body.get("dndStart")))); } catch (Exception e) {}
        }
        if (body.containsKey("dndEnd") && body.get("dndEnd") != null) {
            try { prefs.setDndEnd(LocalTime.parse(String.valueOf(body.get("dndEnd")))); } catch (Exception e) {}
        }
        return ResponseEntity.ok(repo.save(prefs));
    }

    private NotificationPreferences defaultPreferences(UUID userId) {
        NotificationPreferences p = new NotificationPreferences();
        p.setUserId(userId);
        return p;
    }
}

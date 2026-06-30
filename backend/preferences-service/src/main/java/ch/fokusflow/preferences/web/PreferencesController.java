package ch.fokusflow.preferences.web;

import ch.fokusflow.preferences.domain.Preferences;
import ch.fokusflow.preferences.repo.PreferencesRepo;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/preferences")
public class PreferencesController {

  private static final Logger log = LoggerFactory.getLogger(PreferencesController.class);

  private final PreferencesRepo repo;
  private final KafkaTemplate<String, Object> kafka;

  public PreferencesController(PreferencesRepo r, KafkaTemplate<String, Object> k) {
    repo = r;
    kafka = k;
  }

  @GetMapping
  public Preferences getPreferences(Authentication auth){
    UUID userId = UUID.fromString(auth.getName());
    return repo.findById(userId).orElseGet(() -> { 
      Preferences p = new Preferences(); 
      p.setUserId(userId);
      p.setName("");
      p.setEmail("");
      p.setLanguage("de");
      p.setTheme("light");
      p.setNotificationsEnabled(true);
      return repo.save(p); 
    });
  }

  @GetMapping("/me")
  public Preferences me(Authentication auth){
    UUID userId = UUID.fromString(auth.getName());
    return repo.findById(userId).orElseGet(() -> { 
      Preferences p = new Preferences(); 
      p.setUserId(userId);
      p.setName("");
      p.setEmail("");
      p.setLanguage("de");
      p.setTheme("light");
      p.setNotificationsEnabled(true);
      return repo.save(p); 
    });
  }

  @PutMapping("/me")
  public Preferences update(@RequestBody Map<String,Object> body, Authentication auth){
    UUID userId = UUID.fromString(auth.getName());
    Preferences p = repo.findById(userId).orElseGet(() -> { 
      Preferences np = new Preferences(); 
      np.setUserId(userId);
      np.setName("");
      np.setEmail("");
      np.setLanguage("de");
      np.setTheme("light");
      np.setNotificationsEnabled(true);
      return np; 
    });
    if (body.containsKey("name")) p.setName(String.valueOf(body.get("name")));
    if (body.containsKey("email")) p.setEmail(String.valueOf(body.get("email")));
    if (body.containsKey("language")) p.setLanguage(String.valueOf(body.get("language")));
    if (body.containsKey("theme")) p.setTheme(String.valueOf(body.get("theme")));
    if (body.containsKey("notificationsEnabled")) p.setNotificationsEnabled(Boolean.valueOf(String.valueOf(body.get("notificationsEnabled"))));
    if (body.containsKey("timezone")) p.setTimezone(String.valueOf(body.get("timezone")));
    if (body.containsKey("notifyEmail")) p.setNotifyEmail(String.valueOf(body.get("notifyEmail")));
    if (body.containsKey("pushToken")) p.setPushToken(String.valueOf(body.get("pushToken")));
    if (body.containsKey("quietHours")) p.setQuietHours(String.valueOf(body.get("quietHours")));
    if (body.containsKey("notifications")) {
      try {
        p.setNotifications(new com.fasterxml.jackson.databind.ObjectMapper().writeValueAsString(body.get("notifications")));
      } catch (Exception e) {
        p.setNotifications(String.valueOf(body.get("notifications")));
      }
    }
    Preferences saved = repo.save(p);
    try {
      kafka.send("preferences.updated", Map.of("type", "preferences.updated", "userId", userId.toString()));
    } catch (Exception e) {
      log.warn("Could not publish preferences.updated event for user {}: {}", userId, e.getMessage());
    }
    return saved;
  }
}

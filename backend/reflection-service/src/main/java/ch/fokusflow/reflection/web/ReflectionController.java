package ch.fokusflow.reflection.web;

import ch.fokusflow.reflection.domain.Reflection;
import ch.fokusflow.reflection.repo.ReflectionRepo;
import ch.fokusflow.reflection.events.EventPublisher;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;
import java.util.*;

@RestController
@RequestMapping("/api/v1/reflections")
public class ReflectionController {

  private final ReflectionRepo repo; private final EventPublisher events;
  private static final Logger log = LoggerFactory.getLogger(ReflectionController.class);
  public ReflectionController(ReflectionRepo r, EventPublisher e){repo=r; events=e;}

  @GetMapping
  public List<Reflection> mine(Authentication auth){
    log.info("GET /api/v1/reflections called, principal={}", auth == null ? null : auth.getName());
    if (auth == null || auth.getName() == null) {
      throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "authentication required");
    }
    UUID userId = UUID.fromString(auth.getName());
    return repo.findByUserId(userId);
  }

  @GetMapping("/today")
  public List<Reflection> getTodayReflections(Authentication auth){
    log.info("GET /api/v1/reflections/today called, principal={}", auth == null ? null : auth.getName());
    if (auth == null || auth.getName() == null) {
      throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "authentication required");
    }
    UUID userId = UUID.fromString(auth.getName());
    List<Reflection> allReflections = repo.findByUserId(userId);
    // Filter for today's reflections (simple date check)
    java.time.LocalDate today = java.time.LocalDate.now();
    return allReflections.stream()
      .filter(r -> {
        if (r.getCreatedAt() == null) return false;
        java.time.LocalDate refDate = r.getCreatedAt().toLocalDate();
        return refDate.equals(today);
      })
      .toList();
  }
  
  @GetMapping("/summary")
  public Map<String, Object> summary(Authentication auth){
    log.info("GET /api/v1/reflections/summary called, principal={}", auth == null ? null : auth.getName());
    if (auth == null || auth.getName() == null) {
      throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "authentication required");
    }
    UUID userId = UUID.fromString(auth.getName());
    List<Reflection> reflections = repo.findByUserId(userId);
    
    // Calculate summary statistics
    int count = reflections.size();
    Double average = null;
    int completedGoals = 0;
    
    if (count > 0) {
      double sum = 0;
      for (Reflection r : reflections) {
        if (r.getScore() != null) {
          sum += r.getScore();
        }
      }
      average = count > 0 ? sum / count : null;
      // For now, assume completed goals equals reflection count
      completedGoals = count;
    }
    
    Map<String, Object> result = new HashMap<>();
    result.put("average", average);
    result.put("count", count);
    result.put("completedGoals", completedGoals);
    return result;
  }

  @PostMapping
  public Reflection create(@RequestBody Map<String, Object> body, Authentication auth){
    log.info("POST /api/v1/reflections called, principal={}, body={}", auth == null ? null : auth.getName(), body);
    if (auth == null || auth.getName() == null) {
      throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "authentication required");
    }
    UUID userId = UUID.fromString(auth.getName());
    Reflection ref = new Reflection();
    ref.setUserId(userId);
    Object fb = body.get("focusBlockId");
    if (fb == null) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "focusBlockId is required");
    }
    try {
      UUID focusBlockId = UUID.fromString(String.valueOf(fb));
      ref.setFocusBlockId(focusBlockId);
    } catch (IllegalArgumentException iae) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "focusBlockId is not a valid UUID");
    }

    if (body.containsKey("score")) {
      try {
        ref.setScore(Integer.parseInt(String.valueOf(body.get("score"))));
      } catch (NumberFormatException nfe) {
        throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "score must be an integer");
      }
    }
    if (body.containsKey("note")) ref.setNote(String.valueOf(body.get("note")));

    try {
      Reflection saved = repo.save(ref);
      events.publish("reflection.created", Map.of("type","reflection.created","userId",userId.toString(),"reflectionId",saved.getId().toString()));
      return saved;
    } catch (Exception e) {
      log.error("failed to save reflection for user {} and focusBlock {}", userId, ref.getFocusBlockId(), e);
      throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "failed to save reflection");
    }
  }
}

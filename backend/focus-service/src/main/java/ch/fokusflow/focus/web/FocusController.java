package ch.fokusflow.focus.web;

import ch.fokusflow.focus.domain.FocusBlock;
import ch.fokusflow.focus.domain.FocusStatus;
import ch.fokusflow.focus.events.EventPublisher;
import ch.fokusflow.focus.events.FocusEvent;
import ch.fokusflow.focus.repo.FocusRepo;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import java.time.OffsetDateTime;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.stream.Collectors;
import java.util.*;

@RestController
@RequestMapping("/api/v1/focus-blocks")
public class FocusController {

  private final FocusRepo repo;
  private final EventPublisher events;
  public FocusController(FocusRepo repo, EventPublisher events){ this.repo=repo; this.events=events; }

  private UUID resolveUserId(Authentication auth) {
    if (auth == null || auth.getName() == null) {
      throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "authentication required");
    }
    return UUID.fromString(auth.getName());
  }

  @GetMapping
  public List<FocusBlock> mine(Authentication auth, @RequestHeader(value = "X-Workspace-Id", required = false) String workspace){
    UUID userId = resolveUserId(auth);
    String ws = resolveWorkspace(workspace);
    return repo.findByUserIdAndWorkspaceId(userId, ws);
  }

  @GetMapping("/today")
  public List<FocusBlock> today(
      @RequestParam(value = "date", required = false) String date,
      Authentication auth,
      @RequestHeader(value = "X-Workspace-Id", required = false) String workspace
  ) {
    UUID userId = resolveUserId(auth);
    String ws = resolveWorkspace(workspace);
    LocalDate targetDate;
    try {
      targetDate = (date == null || date.isBlank()) ? OffsetDateTime.now().toLocalDate() : LocalDate.parse(date);
    } catch (Exception e) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "invalid date");
    }

    return repo.findByUserIdAndWorkspaceId(userId, ws).stream()
      .filter(b -> b.getStartAt() != null && targetDate.equals(b.getStartAt().toLocalDate()))
      .collect(Collectors.toList());
  }

  @GetMapping("/current")
  public ResponseEntity<FocusBlock> getCurrentBlock(
      Authentication auth,
      @RequestHeader(value = "X-Workspace-Id", required = false) String workspace) {
    UUID userId = resolveUserId(auth);
    String ws = resolveWorkspace(workspace);
    FocusBlock current = repo.findByUserIdAndWorkspaceId(userId, ws).stream()
      .filter(b -> FocusStatus.STARTED.equals(b.getStatus()) || FocusStatus.PAUSED.equals(b.getStatus()))
      .max(Comparator.comparing(b -> b.getStartAt() != null ? b.getStartAt() : OffsetDateTime.MIN))
      .orElse(null);
    if (current == null) return ResponseEntity.status(HttpStatus.NO_CONTENT).build();
    return ResponseEntity.ok(current);
  }

  @GetMapping("/{id}")
  public FocusBlock getById(@PathVariable("id") UUID id, Authentication auth) {
    if (id == null) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "id required");
    UUID userId = resolveUserId(auth);
    FocusBlock b = repo.findById(id).orElseThrow(() ->
      new ResponseStatusException(HttpStatus.NOT_FOUND, "FocusBlock not found"));
    if (!b.getUserId().equals(userId)) {
      throw new ResponseStatusException(HttpStatus.FORBIDDEN, "not allowed");
    }
    return b;
  }

  @PostMapping
  public FocusBlock create(@RequestBody Map<String,String> body, Authentication auth, @RequestHeader(value = "X-Workspace-Id", required = false) String workspace){
    UUID userId = resolveUserId(auth);
    FocusBlock b = new FocusBlock();
    b.setUserId(userId);
    b.setWorkspaceId(resolveWorkspace(workspace));
    String goal = body.getOrDefault("goal", "Deep Work");
    if (goal.length() > 500) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "goal exceeds maximum length of 500 characters");
    b.setGoal(goal);
    b.setStartAt(OffsetDateTime.parse(body.getOrDefault("startAt", OffsetDateTime.now().toString())));
    b.setEndAt(OffsetDateTime.parse(body.getOrDefault("endAt", OffsetDateTime.now().plusHours(1).toString())));
    b.setColor(body.getOrDefault("color", null));
    String description = body.getOrDefault("description", null);
    if (description != null && description.length() > 2000) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "description exceeds maximum length of 2000 characters");
    b.setDescription(description);
    if (body.containsKey("checkupAt")) {
      try { b.setCheckupAt(OffsetDateTime.parse(body.get("checkupAt"))); } catch (Exception e) { b.setCheckupAt(null); }
    }
    FocusBlock saved = repo.save(b);
    Map<String,Object> meta = new HashMap<>();
    meta.put("goal", saved.getGoal());
    if (saved.getColor() != null) meta.put("color", saved.getColor());
    if (saved.getCheckupAt() != null) meta.put("checkupAt", saved.getCheckupAt());
    events.publish("focus.created", new FocusEvent("focus.created", UUID.randomUUID(), OffsetDateTime.now(), userId, saved.getId(), meta));
    return saved;
  }

  @PatchMapping("{id}/start")
  public Map<String,Object> start(@PathVariable("id") UUID id, Authentication auth){
    if (id == null) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "id required");
    var b = repo.findById(id).orElseThrow();
    UUID userId = resolveUserId(auth);
    if (!b.getUserId().equals(userId)) {
      throw new ResponseStatusException(HttpStatus.FORBIDDEN, "not allowed");
    }
    if (!FocusStatus.PLANNED.equals(b.getStatus()) && !FocusStatus.PAUSED.equals(b.getStatus())) {
      throw new ResponseStatusException(HttpStatus.CONFLICT, "FocusBlock must be PLANNED or PAUSED to start");
    }
    if (FocusStatus.PLANNED.equals(b.getStatus()) && b.getEndAt() != null && b.getEndAt().isBefore(OffsetDateTime.now())) {
      throw new ResponseStatusException(HttpStatus.CONFLICT, "Missed FocusBlock cannot be started");
    }
    b.setStatus(FocusStatus.STARTED); repo.save(b);
    OffsetDateTime checkupAt = null;
    if (b.getStartAt() != null && b.getEndAt() != null) {
      long seconds = java.time.Duration.between(b.getStartAt(), b.getEndAt()).getSeconds();
      checkupAt = b.getStartAt().plusSeconds(seconds / 2);
    }
    Map<String, Object> meta = new HashMap<>();
    meta.put("goal", b.getGoal());
    meta.put("startAt", b.getStartAt());
    meta.put("endAt", b.getEndAt());
    if (checkupAt != null) meta.put("checkupAt", checkupAt);
    events.publish("focus.started", new FocusEvent("focus.started", UUID.randomUUID(), OffsetDateTime.now(), b.getUserId(), b.getId(), meta));
    return Map.of("status","STARTED");
  }

  @PatchMapping("{id}/finish")
  public Map<String,Object> finish(@PathVariable("id") UUID id, Authentication auth){
    if (id == null) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "id required");
    var b = repo.findById(id).orElseThrow();
    UUID userId = resolveUserId(auth);
    if (!b.getUserId().equals(userId)) {
      throw new ResponseStatusException(HttpStatus.FORBIDDEN, "not allowed");
    }
    if (!FocusStatus.STARTED.equals(b.getStatus())) {
      throw new ResponseStatusException(HttpStatus.CONFLICT, "FocusBlock must be STARTED to finish");
    }
    b.setStatus(FocusStatus.FINISHED); repo.save(b);
    events.publish("focus.finished", new FocusEvent("focus.finished", UUID.randomUUID(), OffsetDateTime.now(), b.getUserId(), b.getId(), Map.of("goal", b.getGoal())));
    return Map.of("status","FINISHED");
  }

  @PatchMapping("{id}/pause")
  public Map<String,Object> pause(@PathVariable("id") UUID id, Authentication auth){
    if (id == null) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "id required");
    var b = repo.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "FocusBlock not found"));
    UUID userId = resolveUserId(auth);
    if (!b.getUserId().equals(userId)) {
      throw new ResponseStatusException(HttpStatus.FORBIDDEN, "not allowed");
    }
    if (!FocusStatus.STARTED.equals(b.getStatus())) {
      throw new ResponseStatusException(HttpStatus.CONFLICT, "FocusBlock must be STARTED to pause");
    }
    b.setStatus(FocusStatus.PAUSED); repo.save(b);
    events.publish("focus.paused", new FocusEvent("focus.paused", UUID.randomUUID(), OffsetDateTime.now(), b.getUserId(), b.getId(), Map.of("goal", b.getGoal())));
    return Map.of("status","PAUSED");
  }

  @PatchMapping("{id}/resume")
  public Map<String,Object> resume(@PathVariable("id") UUID id, Authentication auth){
    if (id == null) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "id required");
    var b = repo.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "FocusBlock not found"));
    UUID userId = resolveUserId(auth);
    if (!b.getUserId().equals(userId)) {
      throw new ResponseStatusException(HttpStatus.FORBIDDEN, "not allowed");
    }
    if (!FocusStatus.PAUSED.equals(b.getStatus())) {
      throw new ResponseStatusException(HttpStatus.CONFLICT, "FocusBlock must be PAUSED to resume");
    }
    b.setStatus(FocusStatus.STARTED); repo.save(b);
    events.publish("focus.resumed", new FocusEvent("focus.resumed", UUID.randomUUID(), OffsetDateTime.now(), b.getUserId(), b.getId(), Map.of("goal", b.getGoal())));
    return Map.of("status","STARTED");
  }

  @PutMapping("{id}")
  public FocusBlock update(@PathVariable("id") UUID id, @RequestBody Map<String,String> body, Authentication auth, @RequestHeader(value = "X-Workspace-Id", required = false) String workspace){
    if (id == null) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "id required");
    var b = repo.findById(id).orElseThrow();
    UUID userId = resolveUserId(auth);
    String ws = resolveWorkspace(workspace);
    if (!Objects.equals(b.getWorkspaceId(), ws)) {
      throw new ResponseStatusException(HttpStatus.FORBIDDEN, "workspace mismatch");
    }
    if (!Objects.equals(b.getUserId(), userId)) throw new ResponseStatusException(HttpStatus.FORBIDDEN, "not allowed");
    if (body.containsKey("goal")) {
      String g = body.get("goal");
      if (g != null && g.length() > 500) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "goal exceeds maximum length of 500 characters");
      b.setGoal(g);
    }
    if (body.containsKey("startAt")) b.setStartAt(OffsetDateTime.parse(body.get("startAt")));
    if (body.containsKey("endAt")) b.setEndAt(OffsetDateTime.parse(body.get("endAt")));
    if (body.containsKey("color")) b.setColor(body.get("color"));
    if (body.containsKey("description")) {
      String d = body.get("description");
      if (d != null && d.length() > 2000) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "description exceeds maximum length of 2000 characters");
      b.setDescription(d);
    }
    if (body.containsKey("checkupAt")) {
      try { b.setCheckupAt(OffsetDateTime.parse(body.get("checkupAt"))); } catch (Exception e) { b.setCheckupAt(null); }
    }
    FocusBlock saved = repo.save(b);
    Map<String,Object> meta = new HashMap<>(); meta.put("goal", saved.getGoal()); if (saved.getColor()!=null) meta.put("color", saved.getColor());
    if (saved.getDescription()!=null) meta.put("description", saved.getDescription());
    if (saved.getCheckupAt()!=null) meta.put("checkupAt", saved.getCheckupAt());
    events.publish("focus.updated", new FocusEvent("focus.updated", UUID.randomUUID(), OffsetDateTime.now(), userId, saved.getId(), meta));
    return saved;
  }

  @DeleteMapping("{id}")
  public Map<String,Object> delete(@PathVariable("id") UUID id, Authentication auth){
    if (id == null) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "id required");
    var b = repo.findById(id).orElseThrow();
    UUID userId = resolveUserId(auth);
    if (!b.getUserId().equals(userId)) throw new ResponseStatusException(HttpStatus.FORBIDDEN, "not allowed");
    repo.deleteById(id);
    events.publish("focus.deleted", new FocusEvent("focus.deleted", UUID.randomUUID(), OffsetDateTime.now(), userId, b.getId(), Map.of("goal", b.getGoal())));
    return Map.of("deleted", true);
  }

  private String resolveWorkspace(String header) {
    if (header == null || header.isBlank()) return "personal";
    return header.trim();
  }
}

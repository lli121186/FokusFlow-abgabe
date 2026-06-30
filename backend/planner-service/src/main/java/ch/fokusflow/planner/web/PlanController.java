package ch.fokusflow.planner.web;

import ch.fokusflow.planner.domain.Plan;
import ch.fokusflow.planner.domain.ShareRole;
import ch.fokusflow.planner.repo.PlanRepository;
import ch.fokusflow.planner.repo.PlanShareRepository;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import java.time.LocalDate;
import java.util.*;

@RestController
@RequestMapping("/api/v1/plans")
public class PlanController {

    private final PlanRepository repo;
    private final PlanShareRepository shareRepo;
    public PlanController(PlanRepository repo, PlanShareRepository shareRepo) {
        this.repo = repo;
        this.shareRepo = shareRepo;
    }

    @GetMapping
    public ResponseEntity<List<Plan>> myPlans(Authentication auth, @RequestHeader(value = "X-Workspace-Id", required = false) String workspace) {
        if (auth == null || auth.getName() == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        UUID userId = UUID.fromString(auth.getName());
        String ws = (workspace == null || workspace.isBlank()) ? "personal" : workspace.trim();
        List<Plan> plans = new ArrayList<>(repo.findByUserIdAndWorkspaceId(userId, ws));
        shareRepo.findByUserId(userId).stream()
            .map(share -> repo.findById(share.getPlanId()))
            .filter(Optional::isPresent)
            .map(Optional::get)
            .filter(plan -> ws.equals(plan.getWorkspaceId()))
            .filter(plan -> plans.stream().noneMatch(existing -> existing.getId().equals(plan.getId())))
            .forEach(plans::add);
        return ResponseEntity.ok(plans);
    }

    @GetMapping("/daily")
    public ResponseEntity<List<Plan>> getDailyGoals(Authentication auth, @RequestHeader(value = "X-Workspace-Id", required = false) String workspace) {
        if (auth == null || auth.getName() == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        UUID userId = UUID.fromString(auth.getName());
        String ws = (workspace == null || workspace.isBlank()) ? "personal" : workspace.trim();
        // Return plans for today (we'll treat all plans as daily goals for now)
        List<Plan> plans = repo.findByUserIdAndWorkspaceId(userId, ws);
        return ResponseEntity.ok(plans);
    }

    @PostMapping
    public ResponseEntity<Plan> create(@RequestBody Map<String, String> body, Authentication auth, @RequestHeader(value = "X-Workspace-Id", required = false) String workspace) {
        if (auth == null || auth.getName() == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        UUID userId = UUID.fromString(auth.getName());
        Plan p = new Plan();
        p.setUserId(userId);
        p.setWorkspaceId((workspace == null || workspace.isBlank()) ? "personal" : workspace.trim());
        p.setTitle(body.getOrDefault("title", "My Week"));
        p.setWeekStart(LocalDate.parse(body.getOrDefault("weekStart", LocalDate.now().toString())));
        Plan saved = repo.save(p);
        return ResponseEntity.status(HttpStatus.CREATED).body(saved);
    }

    @PutMapping("/{id}")
    public ResponseEntity<Plan> update(@PathVariable UUID id, @RequestBody Map<String, String> body, Authentication auth) {
        if (auth == null || auth.getName() == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        UUID userId = UUID.fromString(auth.getName());
        Optional<Plan> existing = repo.findById(id);
        if (existing.isEmpty()) return ResponseEntity.notFound().build();
        Plan p = existing.get();
        if (!p.getUserId().equals(userId)
                && !shareRepo.existsByPlanIdAndUserIdAndRoleIn(id, userId, List.of(ShareRole.EDITOR))) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }
        if (body.containsKey("title")) p.setTitle(body.get("title"));
        if (body.containsKey("weekStart")) p.setWeekStart(LocalDate.parse(body.get("weekStart")));
        return ResponseEntity.ok(repo.save(p));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable UUID id, Authentication auth) {
        if (auth == null || auth.getName() == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        UUID userId = UUID.fromString(auth.getName());
        Optional<Plan> existing = repo.findById(id);
        if (existing.isEmpty()) return ResponseEntity.notFound().build();
        if (!existing.get().getUserId().equals(userId)) return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        repo.deleteById(id);
        return ResponseEntity.noContent().build();
    }
}

package ch.fokusflow.planner.web;

import ch.fokusflow.planner.domain.Plan;
import ch.fokusflow.planner.domain.PlanShare;
import ch.fokusflow.planner.domain.ShareRole;
import ch.fokusflow.planner.repo.PlanRepository;
import ch.fokusflow.planner.repo.PlanShareRepository;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/plans/{planId}/shares")
public class PlanShareController {

    private final PlanRepository planRepo;
    private final PlanShareRepository shareRepo;

    public PlanShareController(PlanRepository planRepo, PlanShareRepository shareRepo) {
        this.planRepo = planRepo;
        this.shareRepo = shareRepo;
    }

    private boolean canManage(UUID planId, UUID currentUserId) {
        if (planId == null || currentUserId == null) return false;
        Optional<Plan> plan = planRepo.findById(planId);
        if (plan.isEmpty()) return false;
        return plan.get().getUserId().equals(currentUserId);
    }

    @GetMapping
    public ResponseEntity<List<PlanShare>> getShares(@PathVariable UUID planId, Authentication auth) {
        if (auth == null) return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        UUID userId = UUID.fromString(auth.getName());
        if (!canManage(planId, userId)) return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        return ResponseEntity.ok(shareRepo.findByPlanId(planId));
    }

    @PostMapping
    public ResponseEntity<?> addShare(@PathVariable UUID planId, @RequestBody Map<String, String> body, Authentication auth) {
        if (auth == null) return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        UUID currentUserId = UUID.fromString(auth.getName());
        if (!canManage(planId, currentUserId)) return ResponseEntity.status(HttpStatus.FORBIDDEN).build();

        // Max 5 people total (owner + 4 shared)
        if (shareRepo.countByPlanId(planId) >= 4) {
            return ResponseEntity.badRequest().body(Map.of("message", "Ein Plan kann mit maximal 5 Personen geteilt werden."));
        }

        UUID targetUserId;
        try {
            targetUserId = UUID.fromString(body.getOrDefault("userId", ""));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("message", "Ungültige userId"));
        }

        ShareRole role;
        try {
            role = ShareRole.valueOf(body.getOrDefault("role", "VIEWER").toUpperCase());
        } catch (IllegalArgumentException e) {
            role = ShareRole.VIEWER;
        }
        if (role == ShareRole.OWNER) {
            return ResponseEntity.badRequest().body(Map.of("message", "OWNER kann nicht als Freigaberolle vergeben werden."));
        }

        PlanShare share = new PlanShare();
        share.setPlanId(planId);
        share.setUserId(targetUserId);
        share.setRole(role);
        shareRepo.save(share);
        return ResponseEntity.status(HttpStatus.CREATED).body(share);
    }

    @PatchMapping("/{targetUserId}")
    public ResponseEntity<?> updateShare(@PathVariable UUID planId, @PathVariable UUID targetUserId,
                                          @RequestBody Map<String, String> body, Authentication auth) {
        if (auth == null) return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        UUID currentUserId = UUID.fromString(auth.getName());
        if (!canManage(planId, currentUserId)) return ResponseEntity.status(HttpStatus.FORBIDDEN).build();

        Optional<PlanShare> shareOpt = shareRepo.findByPlanIdAndUserId(planId, targetUserId);
        if (shareOpt.isEmpty()) return ResponseEntity.notFound().build();

        ShareRole role;
        try {
            role = ShareRole.valueOf(body.getOrDefault("role", "VIEWER").toUpperCase());
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("message", "Ungültige Rolle"));
        }

        if (role == ShareRole.OWNER) {
            return ResponseEntity.badRequest().body(Map.of("message", "OWNER kann nicht als Freigaberolle vergeben werden."));
        }

        PlanShare share = shareOpt.get();
        share.setRole(role);
        shareRepo.save(share);
        return ResponseEntity.ok(share);
    }

    @DeleteMapping("/{targetUserId}")
    public ResponseEntity<Void> removeShare(@PathVariable UUID planId, @PathVariable UUID targetUserId, Authentication auth) {
        if (auth == null) return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        UUID currentUserId = UUID.fromString(auth.getName());
        if (!canManage(planId, currentUserId)) return ResponseEntity.status(HttpStatus.FORBIDDEN).build();

        if (shareRepo.findByPlanIdAndUserId(planId, targetUserId).isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        shareRepo.deleteByPlanIdAndUserId(planId, targetUserId);
        return ResponseEntity.noContent().build();
    }
}

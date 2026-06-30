package ch.fokusflow.planner.web;

import ch.fokusflow.planner.domain.DayGoal;
import ch.fokusflow.planner.repo.DayGoalRepository;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.*;

@RestController
@RequestMapping("/api/v1/goals")
public class GoalController {

    private final DayGoalRepository repo;
    
    public GoalController(DayGoalRepository repo) { 
        this.repo = repo; 
    }

    @GetMapping("/daily")
    public ResponseEntity<List<DayGoal>> getDailyGoals(
            Authentication auth, 
            @RequestHeader(value = "X-Workspace-Id", required = false) String workspace,
            @RequestParam(value = "date", required = false) String dateStr) {
        
        if (auth == null || auth.getName() == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        
        UUID userId = UUID.fromString(auth.getName());
        String ws = (workspace == null || workspace.isBlank()) ? "personal" : workspace.trim();
        
        // If date is provided, filter by that date; otherwise return today's goals
        if (dateStr != null && !dateStr.isBlank()) {
            try {
                LocalDate date = LocalDate.parse(dateStr);
                List<DayGoal> goals = repo.findByUserIdAndWorkspaceIdAndGoalDate(userId, ws, date);
                return ResponseEntity.ok(goals);
            } catch (Exception e) {
                return ResponseEntity.badRequest().build();
            }
        }
        
        // Return today's goals by default
        LocalDate today = LocalDate.now();
        List<DayGoal> goals = repo.findByUserIdAndWorkspaceIdAndGoalDate(userId, ws, today);
        return ResponseEntity.ok(goals);
    }

    @GetMapping("/daily/android")
    public ResponseEntity<List<DayGoal>> getDailyGoalsAndroid(
            Authentication auth, 
            @RequestHeader(value = "X-Workspace-Id", required = false) String workspace) {
        
        if (auth == null || auth.getName() == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        
        UUID userId = UUID.fromString(auth.getName());
        String ws = (workspace == null || workspace.isBlank()) ? "personal" : workspace.trim();
        
        // Return today's goals for Android app
        LocalDate today = LocalDate.now();
        List<DayGoal> goals = repo.findByUserIdAndWorkspaceIdAndGoalDate(userId, ws, today);
        return ResponseEntity.ok(goals);
    }

    @PostMapping
    public ResponseEntity<DayGoal> createGoal(
            @RequestBody Map<String, Object> body, 
            Authentication auth, 
            @RequestHeader(value = "X-Workspace-Id", required = false) String workspace) {
        
        if (auth == null || auth.getName() == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        
        UUID userId = UUID.fromString(auth.getName());
        String ws = (workspace == null || workspace.isBlank()) ? "personal" : workspace.trim();
        
        DayGoal goal = new DayGoal();
        goal.setUserId(userId);
        goal.setWorkspaceId(ws);
        goal.setTitle((String) body.getOrDefault("title", "New Goal"));
        goal.setCompleted((Boolean) body.getOrDefault("completed", false));
        
        // Parse date from body or use today
        String dateStr = (String) body.get("date");
        if (dateStr != null && !dateStr.isBlank()) {
            try {
                goal.setGoalDate(LocalDate.parse(dateStr));
            } catch (Exception e) {
                goal.setGoalDate(LocalDate.now());
            }
        } else {
            goal.setGoalDate(LocalDate.now());
        }
        
        // Set score if provided
        if (body.containsKey("score")) {
            Object scoreObj = body.get("score");
            if (scoreObj instanceof Integer) {
                goal.setScore((Integer) scoreObj);
            } else if (scoreObj != null) {
                try {
                    goal.setScore(Integer.parseInt(scoreObj.toString()));
                } catch (NumberFormatException e) {
                    // Ignore invalid score
                }
            }
        }
        
        DayGoal saved = repo.save(goal);
        return ResponseEntity.status(HttpStatus.CREATED).body(saved);
    }

    @PutMapping("/{id}")
    public ResponseEntity<DayGoal> updateGoal(
            @PathVariable UUID id,
            @RequestBody Map<String, Object> body, 
            Authentication auth) {
        
        if (auth == null || auth.getName() == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        
        Optional<DayGoal> existing = repo.findById(id);
        if (existing.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        
        DayGoal goal = existing.get();
        UUID userId = UUID.fromString(auth.getName());
        
        // Verify ownership
        if (!goal.getUserId().equals(userId)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }
        
        // Update fields
        if (body.containsKey("title")) {
            goal.setTitle((String) body.get("title"));
        }
        if (body.containsKey("completed")) {
            goal.setCompleted((Boolean) body.get("completed"));
        }
        if (body.containsKey("score")) {
            Object scoreObj = body.get("score");
            if (scoreObj instanceof Integer) {
                goal.setScore((Integer) scoreObj);
            } else if (scoreObj != null) {
                try {
                    goal.setScore(Integer.parseInt(scoreObj.toString()));
                } catch (NumberFormatException e) {
                    // Ignore invalid score
                }
            }
        }
        if (body.containsKey("date")) {
            String dateStr = (String) body.get("date");
            if (dateStr != null && !dateStr.isBlank()) {
                try {
                    goal.setGoalDate(LocalDate.parse(dateStr));
                } catch (Exception e) {
                    // Ignore invalid date
                }
            }
        }
        
        DayGoal updated = repo.save(goal);
        return ResponseEntity.ok(updated);
    }

    @PutMapping("/{id}/score")
    public ResponseEntity<DayGoal> scoreGoal(
            @PathVariable UUID id,
            @RequestBody Map<String, Integer> scoreData, 
            Authentication auth) {
        
        if (auth == null || auth.getName() == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        
        Optional<DayGoal> existing = repo.findById(id);
        if (existing.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        
        DayGoal goal = existing.get();
        UUID userId = UUID.fromString(auth.getName());
        
        // Verify ownership
        if (!goal.getUserId().equals(userId)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }
        
        // Update score
        Integer score = scoreData.get("score");
        if (score != null) {
            goal.setScore(score);
        }
        
        DayGoal updated = repo.save(goal);
        return ResponseEntity.ok(updated);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteGoal(
            @PathVariable UUID id,
            Authentication auth) {
        
        if (auth == null || auth.getName() == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        
        Optional<DayGoal> existing = repo.findById(id);
        if (existing.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        
        DayGoal goal = existing.get();
        UUID userId = UUID.fromString(auth.getName());
        
        // Verify ownership
        if (!goal.getUserId().equals(userId)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }
        
        repo.delete(goal);
        return ResponseEntity.noContent().build();
    }
}

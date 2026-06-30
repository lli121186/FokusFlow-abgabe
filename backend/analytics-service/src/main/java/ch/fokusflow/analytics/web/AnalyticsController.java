package ch.fokusflow.analytics.web;

import ch.fokusflow.analytics.domain.DailyMetrics;
import ch.fokusflow.analytics.repo.DailyMetricsRepo;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/analytics")
public class AnalyticsController {
  private final DailyMetricsRepo repo;
  public AnalyticsController(DailyMetricsRepo r){this.repo=r;}

  @GetMapping("/overview")
  public List<DailyMetrics> overview(@RequestParam String from, @RequestParam String to, @RequestHeader("X-User-Id") String userId){
    UUID u = UUID.fromString(userId);
    LocalDate f = LocalDate.parse(from), t = LocalDate.parse(to);
    return repo.findAll().stream().filter(d -> d.getUserId().equals(u) && !d.getDay().isBefore(f) && !d.getDay().isAfter(t)).toList();
  }
}

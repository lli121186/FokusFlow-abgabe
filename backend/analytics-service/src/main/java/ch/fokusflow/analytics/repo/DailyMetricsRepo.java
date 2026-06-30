package ch.fokusflow.analytics.repo;
import ch.fokusflow.analytics.domain.DailyMetrics;
import ch.fokusflow.analytics.domain.DailyMetricsPK;
import org.springframework.data.jpa.repository.JpaRepository;
public interface DailyMetricsRepo extends JpaRepository<DailyMetrics, DailyMetricsPK> {}

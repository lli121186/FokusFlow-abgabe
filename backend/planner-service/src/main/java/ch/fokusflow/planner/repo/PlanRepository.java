package ch.fokusflow.planner.repo;

import ch.fokusflow.planner.domain.Plan;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.UUID;

public interface PlanRepository extends JpaRepository<Plan, UUID> {
    List<Plan> findByUserIdAndWorkspaceId(UUID userId, String workspaceId);
}

package ch.fokusflow.planner.repo;

import ch.fokusflow.planner.domain.PlanShare;
import ch.fokusflow.planner.domain.ShareRole;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface PlanShareRepository extends JpaRepository<PlanShare, PlanShare.PlanShareId> {
    List<PlanShare> findByPlanId(UUID planId);
    List<PlanShare> findByUserId(UUID userId);
    Optional<PlanShare> findByPlanIdAndUserId(UUID planId, UUID userId);
    long countByPlanId(UUID planId);
    boolean existsByPlanIdAndUserIdAndRoleIn(UUID planId, UUID userId, List<ShareRole> roles);
    void deleteByPlanIdAndUserId(UUID planId, UUID userId);
}

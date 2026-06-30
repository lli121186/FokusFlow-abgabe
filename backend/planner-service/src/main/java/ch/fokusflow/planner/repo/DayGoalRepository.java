package ch.fokusflow.planner.repo;

import ch.fokusflow.planner.domain.DayGoal;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@Repository
public interface DayGoalRepository extends JpaRepository<DayGoal, UUID> {
    List<DayGoal> findByUserIdAndWorkspaceId(UUID userId, String workspaceId);
    List<DayGoal> findByUserIdAndWorkspaceIdAndGoalDate(UUID userId, String workspaceId, LocalDate goalDate);
}

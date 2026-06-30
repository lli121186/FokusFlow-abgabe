package ch.fokusflow.focus.repo;
import ch.fokusflow.focus.domain.FocusBlock;
import ch.fokusflow.focus.domain.FocusStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.UUID;
public interface FocusRepo extends JpaRepository<FocusBlock, UUID> {
  List<FocusBlock> findByUserIdAndWorkspaceId(UUID userId, String workspaceId);
  List<FocusBlock> findByStatusAndStartAtBefore(FocusStatus status, java.time.OffsetDateTime before);
  List<FocusBlock> findByStatusAndEndAtBefore(FocusStatus status, java.time.OffsetDateTime before);
}

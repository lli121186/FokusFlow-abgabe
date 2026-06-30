package ch.fokusflow.reflection.repo;
import ch.fokusflow.reflection.domain.Reflection;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.UUID;
public interface ReflectionRepo extends JpaRepository<Reflection, UUID> {
  List<Reflection> findByUserId(UUID userId);
  List<Reflection> findByFocusBlockId(UUID blockId);
}

package ch.fokusflow.preferences.repo;
import ch.fokusflow.preferences.domain.Preferences;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.UUID;
public interface PreferencesRepo extends JpaRepository<Preferences, UUID> {}

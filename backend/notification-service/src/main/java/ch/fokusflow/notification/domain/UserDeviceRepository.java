package ch.fokusflow.notification.domain;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface UserDeviceRepository extends JpaRepository<UserDevice, UUID> {
    List<UserDevice> findByUserIdAndRevokedAtIsNull(UUID userId);
    Optional<UserDevice> findByFcmToken(String fcmToken);

    @Modifying
    @Transactional
    @Query("UPDATE UserDevice d SET d.lastSeenAt = :now WHERE d.fcmToken = :token")
    int updateLastSeen(String token, OffsetDateTime now);
}

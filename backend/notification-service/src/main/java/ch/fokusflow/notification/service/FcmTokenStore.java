package ch.fokusflow.notification.service;

import ch.fokusflow.notification.domain.UserDevice;
import ch.fokusflow.notification.domain.UserDeviceRepository;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.util.Collections;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Component
public class FcmTokenStore {

    private final UserDeviceRepository deviceRepository;

    public FcmTokenStore(UserDeviceRepository deviceRepository) {
        this.deviceRepository = deviceRepository;
    }

    @Transactional
    public void save(UUID userId, String token) {
        if (userId == null || token == null || token.isBlank()) {
            return;
        }
        String trimmed = token.trim();
        Optional<UserDevice> existing = deviceRepository.findByFcmToken(trimmed);
        if (existing.isPresent()) {
            UserDevice device = existing.get();
            // Re-associate with user if it changed and refresh last seen
            device.setUserId(userId);
            device.setLastSeenAt(OffsetDateTime.now());
            if (device.getRevokedAt() != null) {
                device.setRevokedAt(null);
            }
            deviceRepository.save(device);
        } else {
            UserDevice device = new UserDevice();
            device.setUserId(userId);
            device.setFcmToken(trimmed);
            deviceRepository.save(device);
        }
    }

    @Transactional
    public void remove(UUID userId, String token) {
        if (userId == null || token == null || token.isBlank()) {
            return;
        }
        String trimmed = token.trim();
        deviceRepository.findByFcmToken(trimmed).ifPresent(device -> {
            if (userId.equals(device.getUserId())) {
                device.setRevokedAt(OffsetDateTime.now());
                deviceRepository.save(device);
            }
        });
    }

    @Transactional(readOnly = true)
    public Set<String> get(UUID userId) {
        if (userId == null) {
            return Collections.emptySet();
        }
        return deviceRepository.findByUserIdAndRevokedAtIsNull(userId)
                .stream()
                .map(UserDevice::getFcmToken)
                .collect(Collectors.toSet());
    }
}

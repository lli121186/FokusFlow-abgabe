package ch.fokusflow.notification.service;

import ch.fokusflow.notification.domain.UserDevice;
import ch.fokusflow.notification.domain.UserDeviceRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class FcmTokenStoreTest {

    @Mock
    private UserDeviceRepository deviceRepository;

    @InjectMocks
    private FcmTokenStore fcmTokenStore;

    private static final UUID USER_A = UUID.fromString("aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa");
    private static final UUID USER_B = UUID.fromString("bbbbbbbb-bbbb-bbbb-bbbb-bbbbbbbbbbbb");

    // ── save ──────────────────────────────────────────────────────────────────

    @Test
    void save_newToken_createsNewDevice() {
        when(deviceRepository.findByFcmToken("new-token")).thenReturn(Optional.empty());
        when(deviceRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        fcmTokenStore.save(USER_A, "new-token");

        ArgumentCaptor<UserDevice> captor = ArgumentCaptor.forClass(UserDevice.class);
        verify(deviceRepository).save(captor.capture());
        assertThat(captor.getValue().getUserId()).isEqualTo(USER_A);
        assertThat(captor.getValue().getFcmToken()).isEqualTo("new-token");
    }

    @Test
    void save_existingToken_updatesUserIdAndLastSeenAt() {
        UserDevice existing = buildDevice(USER_B, "shared-token", null);
        when(deviceRepository.findByFcmToken("shared-token")).thenReturn(Optional.of(existing));
        when(deviceRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        fcmTokenStore.save(USER_A, "shared-token");

        ArgumentCaptor<UserDevice> captor = ArgumentCaptor.forClass(UserDevice.class);
        verify(deviceRepository).save(captor.capture());
        assertThat(captor.getValue().getUserId()).isEqualTo(USER_A);
        assertThat(captor.getValue().getLastSeenAt()).isNotNull();
    }

    @Test
    void save_revokedToken_clearsRevokedAtAndReactivates() {
        UserDevice revoked = buildDevice(USER_A, "revoked-token", OffsetDateTime.now().minusDays(1));
        when(deviceRepository.findByFcmToken("revoked-token")).thenReturn(Optional.of(revoked));
        when(deviceRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        fcmTokenStore.save(USER_A, "revoked-token");

        ArgumentCaptor<UserDevice> captor = ArgumentCaptor.forClass(UserDevice.class);
        verify(deviceRepository).save(captor.capture());
        assertThat(captor.getValue().getRevokedAt()).isNull();
    }

    @Test
    void save_nullToken_doesNothing() {
        fcmTokenStore.save(USER_A, null);
        verify(deviceRepository, never()).save(any());
    }

    @Test
    void save_blankToken_doesNothing() {
        fcmTokenStore.save(USER_A, "   ");
        verify(deviceRepository, never()).save(any());
    }

    @Test
    void save_nullUserId_doesNothing() {
        fcmTokenStore.save(null, "some-token");
        verify(deviceRepository, never()).save(any());
    }

    // ── remove ────────────────────────────────────────────────────────────────

    @Test
    void remove_byOwner_setsRevokedAt() {
        UserDevice device = buildDevice(USER_A, "my-token", null);
        when(deviceRepository.findByFcmToken("my-token")).thenReturn(Optional.of(device));
        when(deviceRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        fcmTokenStore.remove(USER_A, "my-token");

        ArgumentCaptor<UserDevice> captor = ArgumentCaptor.forClass(UserDevice.class);
        verify(deviceRepository).save(captor.capture());
        assertThat(captor.getValue().getRevokedAt()).isNotNull();
    }

    @Test
    void remove_byNonOwner_doesNotRevoke() {
        // Benutzertrennung: User B cannot revoke User A's token
        UserDevice device = buildDevice(USER_A, "owners-token", null);
        when(deviceRepository.findByFcmToken("owners-token")).thenReturn(Optional.of(device));

        fcmTokenStore.remove(USER_B, "owners-token");

        verify(deviceRepository, never()).save(any());
    }

    @Test
    void remove_tokenNotFound_doesNothing() {
        when(deviceRepository.findByFcmToken("unknown-token")).thenReturn(Optional.empty());

        fcmTokenStore.remove(USER_A, "unknown-token");

        verify(deviceRepository, never()).save(any());
    }

    // ── get ───────────────────────────────────────────────────────────────────

    @Test
    void get_returnsOnlyActiveTokens() {
        UserDevice active  = buildDevice(USER_A, "active-token",  null);
        UserDevice revoked = buildDevice(USER_A, "revoked-token", OffsetDateTime.now().minusDays(1));
        when(deviceRepository.findByUserIdAndRevokedAtIsNull(USER_A)).thenReturn(List.of(active));

        Set<String> tokens = fcmTokenStore.get(USER_A);

        assertThat(tokens).containsExactly("active-token");
        assertThat(tokens).doesNotContain("revoked-token");
    }

    @Test
    void get_nullUserId_returnsEmptySet() {
        Set<String> tokens = fcmTokenStore.get(null);
        assertThat(tokens).isEmpty();
        verify(deviceRepository, never()).findByUserIdAndRevokedAtIsNull(any());
    }

    @Test
    void get_noActiveDevices_returnsEmptySet() {
        when(deviceRepository.findByUserIdAndRevokedAtIsNull(USER_A)).thenReturn(List.of());

        assertThat(fcmTokenStore.get(USER_A)).isEmpty();
    }

    // ── Helper ────────────────────────────────────────────────────────────────

    private UserDevice buildDevice(UUID userId, String token, OffsetDateTime revokedAt) {
        UserDevice d = new UserDevice();
        d.setUserId(userId);
        d.setFcmToken(token);
        d.setRevokedAt(revokedAt);
        return d;
    }
}

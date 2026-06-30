package ch.fokusflow.auth.service;

import ch.fokusflow.auth.model.UserEntity;
import ch.fokusflow.auth.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuthApplicationServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @InjectMocks
    private AuthApplicationService authService;

    private UserEntity testUser;

    @BeforeEach
    void setUp() {
        testUser = new UserEntity();
        testUser.setId(UUID.randomUUID());
        testUser.setEmail("test@example.com");
        testUser.setPasswordHash("hashedPassword123");
    }

    @Test
    void findByEmail_shouldReturnUser_whenUserExists() {
        // Given
        when(userRepository.findByEmail("test@example.com"))
                .thenReturn(Optional.of(testUser));

        // When
        Optional<UserEntity> result = authService.findByEmail("test@example.com");

        // Then
        assertThat(result).isPresent();
        assertThat(result.get().getEmail()).isEqualTo("test@example.com");
        verify(userRepository, times(1)).findByEmail("test@example.com");
    }

    @Test
    void findByEmail_shouldReturnEmpty_whenUserDoesNotExist() {
        // Given
        when(userRepository.findByEmail(anyString())).thenReturn(Optional.empty());

        // When
        Optional<UserEntity> result = authService.findByEmail("nonexistent@example.com");

        // Then
        assertThat(result).isEmpty();
        verify(userRepository, times(1)).findByEmail("nonexistent@example.com");
    }

    @Test
    void findById_shouldReturnUser_whenUserExists() {
        // Given
        UUID userId = testUser.getId();
        when(userRepository.findById(userId)).thenReturn(Optional.of(testUser));

        // When
        Optional<UserEntity> result = authService.findById(userId);

        // Then
        assertThat(result).isPresent();
        assertThat(result.get().getId()).isEqualTo(userId);
        verify(userRepository, times(1)).findById(userId);
    }

    @Test
    void register_shouldCreateNewUser_withValidCredentials() {
        // Password meets all rules: >=10 chars, uppercase, digit, special char
        String email = "newuser@example.com";
        String password = "SecurePass1!";
        String username = "newuser";

        when(userRepository.findByEmail(email)).thenReturn(Optional.empty());
        when(passwordEncoder.encode(password)).thenReturn("hashedPassword");
        when(userRepository.save(any(UserEntity.class))).thenAnswer(invocation -> {
            UserEntity user = invocation.getArgument(0);
            user.setId(UUID.randomUUID());
            return user;
        });

        Map<String, Object> result = authService.register(username, email, password);

        assertThat(result).containsKey("message");
        assertThat(result).containsKey("email");
        assertThat(result).containsKey("id");
        assertThat(result.get("email")).isEqualTo(email);

        verify(userRepository, times(1)).findByEmail(email);
        verify(passwordEncoder, times(1)).encode(password);
        verify(userRepository, times(1)).save(any(UserEntity.class));
    }

    @Test
    void register_shouldThrowException_whenEmailIsEmpty() {
        // When & Then
        assertThatThrownBy(() -> authService.register("user", "", "password"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Email is required");
        
        verify(userRepository, never()).save(any());
    }

    @Test
    void register_shouldThrowException_whenEmailIsNull() {
        // When & Then
        assertThatThrownBy(() -> authService.register("user", null, "password"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Email is required");
        
        verify(userRepository, never()).save(any());
    }

    @Test
    void register_shouldThrowException_whenPasswordIsEmpty() {
        // When & Then
        assertThatThrownBy(() -> authService.register("user", "test@example.com", ""))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Password is required");
        
        verify(userRepository, never()).save(any());
    }

    @Test
    void register_shouldThrowException_whenPasswordIsNull() {
        // When & Then
        assertThatThrownBy(() -> authService.register("user", "test@example.com", null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Password is required");
        
        verify(userRepository, never()).save(any());
    }

    @Test
    void register_shouldThrowException_whenUserAlreadyExists() {
        String existingEmail = "existing@example.com";
        when(userRepository.findByEmail(existingEmail)).thenReturn(Optional.of(testUser));

        assertThatThrownBy(() -> authService.register("user", existingEmail, "ValidPass1!"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("User with this email already exists");

        verify(userRepository, times(1)).findByEmail(existingEmail);
        verify(userRepository, never()).save(any());
    }

    @Test
    void saveUser_shouldPersistUser() {
        // Given
        when(userRepository.save(testUser)).thenReturn(testUser);

        // When
        UserEntity result = authService.saveUser(testUser);

        // Then
        assertThat(result).isEqualTo(testUser);
        verify(userRepository, times(1)).save(testUser);
    }

    @Test
    void register_shouldTrimEmail() {
        String email = "  test@example.com  ";
        String trimmedEmail = "test@example.com";
        String validPassword = "ValidPass1!";

        when(userRepository.findByEmail(trimmedEmail)).thenReturn(Optional.empty());
        when(passwordEncoder.encode(anyString())).thenReturn("hashedPassword");
        when(userRepository.save(any(UserEntity.class))).thenAnswer(invocation -> {
            UserEntity user = invocation.getArgument(0);
            user.setId(UUID.randomUUID());
            return user;
        });

        Map<String, Object> result = authService.register("user", email, validPassword);

        assertThat(result.get("email")).isEqualTo(trimmedEmail);
        verify(userRepository, times(1)).findByEmail(trimmedEmail);
    }

    // ── Passwortrichtlinien (Audit-Anforderung) ───────────────────────────────

    @Test
    void register_shouldReject_passwordTooShort() {
        assertThatThrownBy(() -> authService.register("u", "x@x.com", "Short1!"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("10 characters");
        verify(userRepository, never()).save(any());
    }

    @Test
    void register_shouldReject_passwordWithoutUppercase() {
        assertThatThrownBy(() -> authService.register("u", "x@x.com", "lowercase1!"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("uppercase");
        verify(userRepository, never()).save(any());
    }

    @Test
    void register_shouldReject_passwordWithoutDigit() {
        assertThatThrownBy(() -> authService.register("u", "x@x.com", "NoDigitHere!"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("digit");
        verify(userRepository, never()).save(any());
    }

    @Test
    void register_shouldReject_passwordWithoutSpecialChar() {
        assertThatThrownBy(() -> authService.register("u", "x@x.com", "NoSpecial123"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("special character");
        verify(userRepository, never()).save(any());
    }

    @Test
    void register_shouldReject_passwordExceedingMaxLength() {
        String tooLong = "A1!".repeat(50); // 150 chars > 128 limit
        assertThatThrownBy(() -> authService.register("u", "x@x.com", tooLong))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("128 characters");
        verify(userRepository, never()).save(any());
    }

    @Test
    void register_shouldReject_existingUserEvenWithValidPassword() {
        when(userRepository.findByEmail("x@x.com")).thenReturn(Optional.of(testUser));
        assertThatThrownBy(() -> authService.register("u", "x@x.com", "ValidPass1!"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("User with this email already exists");
    }
}

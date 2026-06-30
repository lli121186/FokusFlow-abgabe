package ch.fokusflow.auth.service;

import ch.fokusflow.auth.model.UserEntity;
import ch.fokusflow.auth.model.UserRole;
import ch.fokusflow.auth.model.UserRoleEntity;
import ch.fokusflow.auth.repository.UserRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;
import java.util.Optional;

@Service
@Transactional
public class AuthApplicationService {
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public AuthApplicationService(UserRepository userRepository, PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional(readOnly = true)
    public Optional<UserEntity> findByEmail(String email) {
        return userRepository.findByEmail(email);
    }
    
    @Transactional(readOnly = true)
    public Optional<UserEntity> findById(java.util.UUID userId) {
        return userRepository.findById(userId);
    }

    public UserEntity saveUser(UserEntity user) {
        return userRepository.save(user);
    }

    public Map<String, Object> register(String username, String email, String password) {
        if (email == null || email.trim().isEmpty()) {
            throw new IllegalArgumentException("Email is required");
        }
        if (password == null || password.isEmpty()) {
            throw new IllegalArgumentException("Password is required");
        }
        if (password.length() < 10) {
            throw new IllegalArgumentException("Password must be at least 10 characters");
        }
        if (password.length() > 128) {
            throw new IllegalArgumentException("Password must not exceed 128 characters");
        }
        if (!password.chars().anyMatch(Character::isUpperCase)) {
            throw new IllegalArgumentException("Password must contain at least one uppercase letter");
        }
        if (!password.chars().anyMatch(Character::isDigit)) {
            throw new IllegalArgumentException("Password must contain at least one digit");
        }
        if (!password.chars().anyMatch(c -> !Character.isLetterOrDigit(c))) {
            throw new IllegalArgumentException("Password must contain at least one special character");
        }

        String normalizedEmail = email.trim();

        // Check if user already exists
        if (userRepository.findByEmail(normalizedEmail).isPresent()) {
            throw new IllegalStateException("User with this email already exists");
        }

        // Create new user
        UserEntity user = new UserEntity();
        user.setEmail(normalizedEmail);
        user.setPasswordHash(passwordEncoder.encode(password));

        // Add default USER role
        UserRoleEntity roleEntity = new UserRoleEntity();
        roleEntity.setRole(UserRole.USER);
        roleEntity.setUser(user);
        user.getRoles().add(roleEntity);

        // Save user
        userRepository.save(user);

        return Map.of(
            "message", "User registered successfully",
            "email", user.getEmail(),
            "id", user.getId()
        );
    }
}

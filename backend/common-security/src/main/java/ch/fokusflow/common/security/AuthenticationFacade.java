package ch.fokusflow.common.security;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

import java.util.UUID;

/**
 * Facade for accessing Spring Security authentication context.
 * Provides convenient methods for extracting user information.
 */
@Component
public class AuthenticationFacade {
    
    /**
     * Get the current authenticated username (subject from JWT).
     * Returns null if not authenticated.
     */
    public String getCurrentUsername() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        return (auth != null && auth.isAuthenticated()) ? auth.getName() : null;
    }
    
    /**
     * Get the current user ID as UUID.
     * The JWT subject now contains the real users.id UUID string.
     * Returns null if not authenticated.
     */
    public UUID getCurrentUserId() {
        String username = getCurrentUsername();
        if (username == null || "anonymousUser".equals(username)) {
            return null;
        }
        return UUID.fromString(username);
    }
    
    /**
     * Get the current Authentication object.
     * Returns null if not authenticated.
     */
    public Authentication getAuthentication() {
        return SecurityContextHolder.getContext().getAuthentication();
    }
    
    /**
     * Check if user is authenticated.
     */
    public boolean isAuthenticated() {
        Authentication auth = getAuthentication();
        return auth != null && auth.isAuthenticated() && !"anonymousUser".equals(auth.getName());
    }
}

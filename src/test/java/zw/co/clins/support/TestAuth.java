package zw.co.clins.support;

import zw.co.clins.entity.Role;
import zw.co.clins.entity.User;
import zw.co.clins.repository.UserRepository;
import zw.co.clins.security.UserPrincipal;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

/**
 * Puts a real {@link UserPrincipal} in the security context. Service-layer code
 * reads the principal through {@code SecurityUtils}, so {@code @WithMockUser} —
 * which installs a plain Spring user — is not enough for these tests.
 */
public final class TestAuth {

    private TestAuth() {
    }

    public static User as(UserRepository users, String username) {
        User user = users.findByUsername(username)
                .orElseThrow(() -> new IllegalStateException("Seeded user missing: " + username));
        authenticate(user);
        return user;
    }

    public static void authenticate(User user) {
        UserPrincipal principal = new UserPrincipal(user);
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities()));
    }

    public static void clear() {
        SecurityContextHolder.clearContext();
    }

    public static boolean hasRole(User user, Role role) {
        return user.getRoles().contains(role);
    }
}

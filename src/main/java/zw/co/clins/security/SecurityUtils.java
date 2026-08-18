package zw.co.clins.security;

import zw.co.clins.entity.Role;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

/** Convenience accessors for the currently authenticated principal. */
public final class SecurityUtils {

    private SecurityUtils() {
    }

    public static UserPrincipal currentPrincipal() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !(auth.getPrincipal() instanceof UserPrincipal principal)) {
            throw new IllegalStateException("No authenticated user in context");
        }
        return principal;
    }

    /** The principal, or null when there is no authenticated caller (e.g. a timer). */
    public static UserPrincipal currentPrincipalOrNull() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        return (auth != null && auth.getPrincipal() instanceof UserPrincipal principal) ? principal : null;
    }

    public static Long currentUserId() {
        return currentPrincipal().getId();
    }

    public static boolean hasRole(Role role) {
        return currentPrincipal().getUser().getRoles().contains(role);
    }

    /** True for staff who may see every customer's data (ADMIN or MANAGER). */
    public static boolean isStaffOverseer() {
        return hasRole(Role.ADMIN) || hasRole(Role.MANAGER);
    }
}

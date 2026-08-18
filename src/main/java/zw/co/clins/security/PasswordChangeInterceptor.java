package zw.co.clins.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import java.time.Instant;
import java.util.List;
import java.util.Map;

/**
 * Holds an account that must set a new password to exactly that task.
 *
 * <p>Without this, {@code mustChangePassword} would be advisory — a flag the UI
 * could simply ignore, leaving an invited-but-unactivated account able to use the
 * whole API. Anything outside the small set of paths needed to choose a password
 * is refused with a machine-readable code the client can act on.
 */
@Component
public class PasswordChangeInterceptor implements HandlerInterceptor {

    /** Paths that must stay reachable so the user can actually finish the change. */
    private static final List<String> ALLOWED_PREFIXES = List.of(
            "/api/auth/",
            "/v3/api-docs",
            "/swagger-ui");

    private static final ObjectMapper MAPPER = new ObjectMapper();

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler)
            throws Exception {
        String path = request.getRequestURI();

        if (!path.startsWith("/api/") || isAllowed(path)) {
            return true;
        }

        UserPrincipal principal = SecurityUtils.currentPrincipalOrNull();
        if (principal == null || !principal.getUser().isMustChangePassword()) {
            return true;
        }

        response.setStatus(HttpStatus.FORBIDDEN.value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        MAPPER.writeValue(response.getOutputStream(), Map.of(
                "timestamp", Instant.now().toString(),
                "status", HttpStatus.FORBIDDEN.value(),
                "error", HttpStatus.FORBIDDEN.getReasonPhrase(),
                "code", "PASSWORD_CHANGE_REQUIRED",
                "message", "You must choose a new password before using the system."));
        return false;
    }

    private boolean isAllowed(String path) {
        // The caller's own profile stays readable so the UI can render who they are.
        if (path.equals("/api/users/me")) {
            return true;
        }
        return ALLOWED_PREFIXES.stream().anyMatch(path::startsWith);
    }
}

package zw.co.clins.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Iterator;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * A sliding-window limit on the unauthenticated auth endpoints.
 *
 * <p>Per-account lockout already stops someone grinding one password, but it does
 * nothing about spraying one password across many usernames, or about hammering
 * the reset endpoint to flood a mailbox. Both are per-caller problems, so the
 * window is keyed by client address and path group.
 *
 * <p>State is in-memory and therefore per-instance: behind several replicas this
 * is a speed bump, not a guarantee. A shared store would be the next step.
 */
@Component
public class RateLimitFilter extends OncePerRequestFilter {

    private static final Logger log = LoggerFactory.getLogger(RateLimitFilter.class);
    private static final ObjectMapper MAPPER = new ObjectMapper();

    /** Paths that are cheap to call and expensive to abuse. */
    private static final Map<String, String> GUARDED = Map.of(
            "/api/auth/login", "login",
            "/api/auth/register", "register",
            "/api/auth/forgot-password", "forgot",
            "/api/auth/reset-password", "reset",
            "/api/auth/refresh", "refresh",
            "/api/auth/token-info", "token-info");

    private final Map<String, Deque<Instant>> hits = new ConcurrentHashMap<>();

    private final boolean enabled;
    private final int maxRequests;
    private final Duration window;

    public RateLimitFilter(@Value("${app.security.rate-limit.enabled:true}") boolean enabled,
                           @Value("${app.security.rate-limit.max-requests:20}") int maxRequests,
                           @Value("${app.security.rate-limit.window-seconds:60}") int windowSeconds) {
        this.enabled = enabled;
        this.maxRequests = maxRequests;
        this.window = Duration.ofSeconds(windowSeconds);
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        String group = GUARDED.get(request.getRequestURI());

        if (!enabled || group == null) {
            filterChain.doFilter(request, response);
            return;
        }

        String key = clientAddress(request) + "|" + group;
        if (exceedsLimit(key)) {
            log.warn("Rate limit hit for {} on {}", clientAddress(request), request.getRequestURI());
            reject(response);
            return;
        }
        filterChain.doFilter(request, response);
    }

    /** Records this call and reports whether the window is now over its allowance. */
    private boolean exceedsLimit(String key) {
        Instant now = Instant.now();
        Instant cutoff = now.minus(window);

        Deque<Instant> timestamps = hits.computeIfAbsent(key, k -> new ArrayDeque<>());
        synchronized (timestamps) {
            for (Iterator<Instant> it = timestamps.iterator(); it.hasNext(); ) {
                if (it.next().isBefore(cutoff)) {
                    it.remove();
                } else {
                    // The deque is in arrival order, so the first live entry ends the sweep.
                    break;
                }
            }
            if (timestamps.size() >= maxRequests) {
                return true;
            }
            timestamps.addLast(now);
            return false;
        }
    }

    private void reject(HttpServletResponse response) throws IOException {
        response.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setHeader("Retry-After", String.valueOf(window.toSeconds()));
        MAPPER.writeValue(response.getOutputStream(), Map.of(
                "timestamp", Instant.now().toString(),
                "status", HttpStatus.TOO_MANY_REQUESTS.value(),
                "error", HttpStatus.TOO_MANY_REQUESTS.getReasonPhrase(),
                "code", "RATE_LIMITED",
                "message", "Too many attempts. Please wait a moment and try again."));
    }

    /** Honours X-Forwarded-For so a reverse proxy doesn't collapse every caller into one bucket. */
    private String clientAddress(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            return forwarded.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }

    /** Drops windows that have gone quiet, so the map cannot grow without bound. */
    public void evictIdle() {
        Instant cutoff = Instant.now().minus(window);
        hits.entrySet().removeIf(entry -> {
            Deque<Instant> timestamps = entry.getValue();
            synchronized (timestamps) {
                return timestamps.isEmpty() || timestamps.peekLast().isBefore(cutoff);
            }
        });
    }
}

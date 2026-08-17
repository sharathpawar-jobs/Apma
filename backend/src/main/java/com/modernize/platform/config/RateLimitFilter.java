package com.modernize.platform.config;

import io.github.bucket4j.Bandwidth;
import io.github.bucket4j.Bucket;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.time.Duration;
import java.util.concurrent.ConcurrentHashMap;

// Basic per-IP rate limiting for the public API surface - none existed
// before this. In-memory, per-instance (the service runs a small, fixed
// number of tasks behind an ALB, so this bounds abuse to roughly
// instance-count x the per-instance limit, not a perfectly precise global
// limit - a real distributed limiter would need a shared store like Redis,
// which this platform doesn't provision today). Deliberately scoped to
// /api/v1/** only: /actuator/health must never be rate-limited, since the
// ALB polls it continuously from its own IP and a blocked health check
// would cause ECS to kill otherwise-healthy tasks.
//
// @Order(HIGHEST_PRECEDENCE) is required - Spring Boot registers plain
// @Component filters at LOWEST_PRECEDENCE by default, which runs AFTER
// Spring Security's filter chain (~order -100). Without this, unauthenticated
// requests get rejected by Security with 401 before ever reaching this
// filter, so it would silently never engage for exactly the unauthenticated
// abuse traffic it's meant to catch (confirmed by a live burst test).
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class RateLimitFilter extends OncePerRequestFilter {

    private static final int CAPACITY = 120;
    private static final Duration REFILL_PERIOD = Duration.ofMinutes(1);

    private final ConcurrentHashMap<String, Bucket> buckets = new ConcurrentHashMap<>();

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        if (!request.getRequestURI().startsWith("/api/v1/")) {
            chain.doFilter(request, response);
            return;
        }

        Bucket bucket = buckets.computeIfAbsent(clientKey(request), key ->
                Bucket.builder()
                        .addLimit(Bandwidth.simple(CAPACITY, REFILL_PERIOD))
                        .build());

        if (bucket.tryConsume(1)) {
            chain.doFilter(request, response);
        } else {
            response.setStatus(429);
            response.setContentType("application/json");
            response.getWriter().write(
                    "{\"error\":\"Too Many Requests\",\"message\":\"Rate limit exceeded. Please slow down and try again shortly.\"}");
        }
    }

    private String clientKey(HttpServletRequest request) {
        String forwardedFor = request.getHeader("X-Forwarded-For");
        if (forwardedFor != null && !forwardedFor.isBlank()) {
            return forwardedFor.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }
}

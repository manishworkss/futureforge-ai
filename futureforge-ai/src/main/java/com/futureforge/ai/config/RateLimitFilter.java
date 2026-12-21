package com.futureforge.ai.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.futureforge.ai.dto.response.ApiResponse;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.lang.NonNull;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Lightweight sliding-window rate limiter protecting auth and API endpoints
 * from brute-force attempts and traffic spikes on a single instance.
 */
@Component
public class RateLimitFilter extends OncePerRequestFilter {

    private static final long WINDOW_MS = 60_000L;
    private static final int MAX_TRACKED_KEYS = 50_000;

    private final ObjectMapper objectMapper;
    private final boolean enabled;
    private final int authLimitPerMinute;
    private final int apiLimitPerMinute;
    private final Map<String, WindowCounter> counters = new ConcurrentHashMap<>();

    public RateLimitFilter(
            ObjectMapper objectMapper,
            @Value("${app.rate-limit.enabled:true}") boolean enabled,
            @Value("${app.rate-limit.auth-per-minute:20}") int authLimitPerMinute,
            @Value("${app.rate-limit.api-per-minute:120}") int apiLimitPerMinute
    ) {
        this.objectMapper = objectMapper;
        this.enabled = enabled;
        this.authLimitPerMinute = authLimitPerMinute;
        this.apiLimitPerMinute = apiLimitPerMinute;
    }

    @Override
    protected void doFilterInternal(
            @NonNull HttpServletRequest request,
            @NonNull HttpServletResponse response,
            @NonNull FilterChain filterChain
    ) throws ServletException, IOException {
        if (!enabled) {
            filterChain.doFilter(request, response);
            return;
        }

        String path = request.getRequestURI();
        if ("/api/health".equals(path) || "/health".equals(path)) {
            filterChain.doFilter(request, response);
            return;
        }

        boolean isAuth = path.startsWith("/api/auth/") || path.startsWith("/oauth2/");
        int limit = isAuth ? authLimitPerMinute : apiLimitPerMinute;
        String bucketKey = (isAuth ? "auth:" : "api:") + resolveClientIp(request);

        if (counters.size() > MAX_TRACKED_KEYS) {
            counters.clear();
        }

        long now = System.currentTimeMillis();
        WindowCounter counter = counters.compute(bucketKey, (k, existing) -> {
            if (existing == null || now - existing.windowStart >= WINDOW_MS) {
                return new WindowCounter(now);
            }
            return existing;
        });

        int count = counter.hits.incrementAndGet();
        int remaining = Math.max(0, limit - count);
        response.setHeader("X-RateLimit-Limit", String.valueOf(limit));
        response.setHeader("X-RateLimit-Remaining", String.valueOf(remaining));

        if (count > limit) {
            response.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
            response.setContentType(MediaType.APPLICATION_JSON_VALUE);
            objectMapper.writeValue(
                    response.getWriter(),
                    ApiResponse.error("Too many requests. Please wait a minute and try again.")
            );
            return;
        }

        filterChain.doFilter(request, response);
    }

    private String resolveClientIp(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            return forwarded.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }

    private static final class WindowCounter {
        final long windowStart;
        final AtomicInteger hits = new AtomicInteger(0);

        WindowCounter(long windowStart) {
            this.windowStart = windowStart;
        }
    }
}

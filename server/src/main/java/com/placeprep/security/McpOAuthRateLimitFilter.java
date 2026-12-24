package com.placeprep.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Deque;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedDeque;

/**
 * Lightweight in-memory sliding-window rate limiter for public OAuth and MCP endpoints.
 * Limits are tuned conservatively per client IP + bucket so legitimate concurrent tool calls
 * succeed uninterrupted while curbing abuse, enumeration, and brute-force attempts.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 20)
public class McpOAuthRateLimitFilter extends OncePerRequestFilter {

    private static final long WINDOW_MS = 60_000L;
    private static final int MAX_BUCKETS = 10_000;

    private final boolean enabled;
    private final int mcpLimitPerMinute;
    private final int tokenLimitPerMinute;
    private final int registerLimitPerMinute;
    private final int authorizeLimitPerMinute;

    private final ConcurrentHashMap<String, Deque<Long>> buckets = new ConcurrentHashMap<>();

    public McpOAuthRateLimitFilter(
            @Value("${placeprep.ratelimit.enabled:true}") boolean enabled,
            @Value("${placeprep.ratelimit.mcp-per-minute:180}") int mcpLimitPerMinute,
            @Value("${placeprep.ratelimit.token-per-minute:60}") int tokenLimitPerMinute,
            @Value("${placeprep.ratelimit.register-per-minute:20}") int registerLimitPerMinute,
            @Value("${placeprep.ratelimit.authorize-per-minute:60}") int authorizeLimitPerMinute
    ) {
        this.enabled = enabled;
        this.mcpLimitPerMinute = mcpLimitPerMinute;
        this.tokenLimitPerMinute = tokenLimitPerMinute;
        this.registerLimitPerMinute = registerLimitPerMinute;
        this.authorizeLimitPerMinute = authorizeLimitPerMinute;
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain
    ) throws ServletException, IOException {
        if (!enabled || "OPTIONS".equalsIgnoreCase(request.getMethod())) {
            filterChain.doFilter(request, response);
            return;
        }

        String path = request.getRequestURI();
        String bucketType;
        int limit;

        if ("/mcp".equals(path) || path.startsWith("/mcp/") || "/api/mcp".equals(path) || path.startsWith("/api/mcp/")) {
            bucketType = "mcp";
            limit = mcpLimitPerMinute;
        } else if ("/oauth/token".equals(path) || "/oauth/revoke".equals(path)) {
            bucketType = "token";
            limit = tokenLimitPerMinute;
        } else if ("/oauth/register".equals(path)) {
            bucketType = "register";
            limit = registerLimitPerMinute;
        } else if ("/oauth/authorize".equals(path) || "/oauth/consent".equals(path)) {
            bucketType = "authorize";
            limit = authorizeLimitPerMinute;
        } else {
            filterChain.doFilter(request, response);
            return;
        }

        String ip = resolveClientIp(request);
        long now = System.currentTimeMillis();
        String key = bucketType + ":" + ip;

        if (buckets.size() > MAX_BUCKETS) {
            pruneOldBuckets(now);
        }

        Deque<Long> timestamps = buckets.computeIfAbsent(key, k -> new ConcurrentLinkedDeque<>());
        long retryAfterSeconds = 0;
        boolean allowed;
        synchronized (timestamps) {
            long cutoff = now - WINDOW_MS;
            while (!timestamps.isEmpty() && timestamps.peekFirst() < cutoff) {
                timestamps.pollFirst();
            }
            if (timestamps.size() >= limit) {
                long oldest = timestamps.peekFirst() != null ? timestamps.peekFirst() : now;
                retryAfterSeconds = Math.max(1L, (oldest + WINDOW_MS - now + 999L) / 1000L);
                allowed = false;
            } else {
                timestamps.addLast(now);
                allowed = true;
            }
        }

        if (!allowed) {
            response.setStatus(429);
            response.setHeader("Retry-After", String.valueOf(retryAfterSeconds));
            response.setContentType("application/json");
            if ("mcp".equals(bucketType)) {
                response.getWriter().write("{\"jsonrpc\":\"2.0\",\"id\":null,\"error\":{\"code\":-32029,\"message\":\"Rate limit exceeded. Please retry shortly.\"}}");
            } else {
                response.getWriter().write("{\"error\":\"temporarily_unavailable\",\"error_description\":\"Rate limit exceeded. Please retry shortly.\"}");
            }
            return;
        }

        filterChain.doFilter(request, response);
    }

    private void pruneOldBuckets(long now) {
        long cutoff = now - WINDOW_MS;
        buckets.entrySet().removeIf(entry -> {
            Deque<Long> q = entry.getValue();
            synchronized (q) {
                while (!q.isEmpty() && q.peekFirst() < cutoff) {
                    q.pollFirst();
                }
                return q.isEmpty();
            }
        });
    }

    private String resolveClientIp(HttpServletRequest request) {
        String xff = request.getHeader("X-Forwarded-For");
        if (xff != null && !xff.isBlank()) {
            int comma = xff.indexOf(',');
            return (comma > 0 ? xff.substring(0, comma) : xff).trim();
        }
        String realIp = request.getHeader("X-Real-IP");
        if (realIp != null && !realIp.isBlank()) {
            return realIp.trim();
        }
        String remote = request.getRemoteAddr();
        return remote != null ? remote : "unknown";
    }
}

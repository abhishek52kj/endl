package com.app.endl.user.management.util;

import io.github.bucket4j.Bandwidth;
import io.github.bucket4j.Bucket;
import io.github.bucket4j.ConsumptionProbe;
import io.github.bucket4j.Refill;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.time.Duration;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * IP+User-Agent–scoped rate limiter for auth-sensitive endpoints.
 *
 * Built on Bucket4j 8.x (artifact: com.bucket4j:bucket4j_jdk17-core).
 * Notes:
 *  - Do NOT import io.github.bucket4j.Bucket4j in 8.x; use Bucket.builder().
 *  - We keep two different policies: one for login/signup, another for OTP/2FA.
 *  - Keys are derived from proxy-aware client IP + User-Agent for basic fairness.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 50) // run early, but after correlation-id if you have one at +40
@RequiredArgsConstructor
public class RateLimitingFilter extends OncePerRequestFilter {

    @Value("${app.ratelimit.auth.capacity:10}")
    private int authCapacity; // max burst for login/signup

    @Value("${app.ratelimit.auth.refill-per-min:5}")
    private int authRefillPerMin; // tokens/min for login/signup

    @Value("${app.ratelimit.verify.capacity:6}")
    private int verifyCapacity; // max burst for verify routes

    @Value("${app.ratelimit.verify.refill-per-min:3}")
    private int verifyRefillPerMin; // tokens/min for verify routes

    /**
     * In-memory local buckets keyed by client signature.
     * If you need horizontal scale, switch to a distributed bucket (Redis/JDBC modules).
     */
    private final Map<String, Bucket> buckets = new ConcurrentHashMap<>();

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        final String p = request.getRequestURI();
        // Limit only authentication-related routes; skip everything else
        return !(p.startsWith("/api/auth/login")
              || p.startsWith("/api/auth/signup")
              || p.startsWith("/api/auth/verify-email")
              || p.startsWith("/api/auth/2fa/"));
    }

    @Override
    protected void doFilterInternal(HttpServletRequest req, HttpServletResponse res, FilterChain chain)
            throws ServletException, IOException {

        final String path = req.getRequestURI();
        final String key = clientKey(req);
        final Bucket bucket = buckets.computeIfAbsent(key, k -> newBucketForPath(path));

        final ConsumptionProbe probe = bucket.tryConsumeAndReturnRemaining(1);
        if (probe.isConsumed()) {
            res.setHeader("X-Rate-Limit-Remaining", Long.toString(probe.getRemainingTokens()));
            chain.doFilter(req, res);
            return;
        }

        // Too many requests – tell client when to retry
        final long waitMs = Duration.ofNanos(probe.getNanosToWaitForRefill()).toMillis();
        final long retryAfterSec = Math.max(1, waitMs / 1000);

        res.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
        res.setHeader("Retry-After", Long.toString(retryAfterSec));
        res.setContentType("application/json");
        res.getWriter().write(
                "{\"error\":\"rate_limited\",\"retryAfterSeconds\":" + retryAfterSec + "}"
        );
    }

    /**
     * Build a Bucket4j bucket policy for the given path segment.
     * Uses classic capacity + greedy refill each minute.
     */
    private Bucket newBucketForPath(String path) {
        final boolean isVerify = path.startsWith("/api/auth/verify-email") || path.startsWith("/api/auth/2fa/");
        final int capacity = isVerify ? verifyCapacity : authCapacity;
        final int refillPerMin = isVerify ? verifyRefillPerMin : authRefillPerMin;

        final Refill refill = Refill.greedy(refillPerMin, Duration.ofMinutes(1));
        final Bandwidth limit = Bandwidth.classic(capacity, refill);

        // IMPORTANT: In 8.x, the builder is on Bucket, not Bucket4j
        return Bucket.builder()
                .addLimit(limit)
                .build();
    }

    /**
     * Derive a coarse client signature key from proxy-aware IP and User-Agent.
     * Behind a reverse proxy/CDN, honor X-Forwarded-For / X-Real-IP / CF-Connecting-IP.
     */
    private static String clientKey(HttpServletRequest req) {
        String ip = firstNonBlankHeader(req, "X-Forwarded-For", "X-Real-IP", "CF-Connecting-IP");
        if (ip != null) {
            // Use the first hop only
            int comma = ip.indexOf(',');
            ip = (comma >= 0) ? ip.substring(0, comma).trim() : ip.trim();
        }
        if (ip == null || ip.isBlank()) {
            ip = req.getRemoteAddr();
        }
        final String ua = req.getHeader("User-Agent");
        return ip + '|' + (ua == null ? "" : ua);
    }

    private static String firstNonBlankHeader(HttpServletRequest req, String... names) {
        for (String name : names) {
            String v = req.getHeader(name);
            if (v != null && !v.isBlank()) {
                return v;
            }
        }
        return null;
    }
}

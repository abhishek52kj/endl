package com.app.endl.user.management.util;

import com.app.endl.user.management.model.RequestLog;
import com.app.endl.user.management.model.User;
import com.app.endl.user.management.repository.UserRepository;
import com.app.endl.user.management.service.RequestAuditService;
import jakarta.servlet.Filter; // NEW IMPORT
import jakarta.servlet.FilterChain;
import jakarta.servlet.FilterConfig; // NEW IMPORT
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.net.InetAddress;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

// CRITICAL FIX: Retain @Component for dependency injection, but remove @Order
@Component
@RequiredArgsConstructor
public class RequestLoggingFilter extends OncePerRequestFilter {

    private static final String CORRELATION_MDC_KEY = "correlationId";

    private final RequestAuditService requestAuditService;
    private final UserRepository userRepository;

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        final String p = request.getRequestURI();
        return p.startsWith("/swagger-ui")
            || p.startsWith("/v3/api-docs")
            || p.startsWith("/actuator/prometheus");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest req, HttpServletResponse res, FilterChain chain)
            throws ServletException, IOException {

        final long startNs = System.nanoTime();
        int statusAfter = 500;

        try {
            chain.doFilter(req, res);
            statusAfter = res.getStatus();
        } finally {
            long durationMs = (System.nanoTime() - startNs) / 1_000_000;
            if (durationMs <= 0) durationMs = 1;

            Long userId = null;
            String username = null;
            Authentication auth = SecurityContextHolder.getContext().getAuthentication();
            if (auth != null && auth.isAuthenticated() && !"anonymousUser".equals(auth.getPrincipal())) {
                username = auth.getName();
                userId = userRepository.findByUsername(username).map(User::getId).orElse(null);
            }

            String ip = clientIp(req);
            String ua = Optional.ofNullable(req.getHeader("User-Agent")).orElse(null);
            UUID corr = correlationFromMDC();

            RequestLog row = RequestLog.builder()
                    .ts(Instant.now())
                    .httpMethod(req.getMethod())
                    .requestPath(req.getRequestURI()) 
                    .query(req.getQueryString())
                    .statusCode(statusAfter) 
                    .responseTimeMs(durationMs)
                    .ip(ip)
                    .userId(userId)
                    .username(username)
                    .correlationId(corr)
                    .userAgent(ua)
                    .build();

            try {
                requestAuditService.save(row);
            } catch (Exception ignore) {
            }
        }
    }

    // --- Utility Methods (clientIp, correlationFromMDC, etc.) ---
    
    private static UUID correlationFromMDC() {
        String v = MDC.get(CORRELATION_MDC_KEY);
        try {
            return (v == null || v.isBlank()) ? UUID.randomUUID() : UUID.fromString(v);
        } catch (IllegalArgumentException e) {
            return UUID.randomUUID();
        }
    }

    private static String clientIp(HttpServletRequest req) {
        String h = headerFirstNonEmpty(req, "X-Forwarded-For", "X-Real-IP", "CF-Connecting-IP");
        if (h != null) {
            String first = h.split(",")[0].trim();
            return normalizeIp(first);
        }
        return normalizeIp(req.getRemoteAddr());
    }

    private static String headerFirstNonEmpty(HttpServletRequest req, String... names) {
        for (String n : names) {
            String v = req.getHeader(n);
            if (v != null && !v.isBlank()) return v;
        }
        return null;
    }

    private static String normalizeIp(String ip) {
        try {
            return InetAddress.getByName(ip).getHostAddress();
        } catch (Exception e) {
            return ip;
        }
    }
}
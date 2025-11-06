package com.app.endl.user.management.util;

import com.app.endl.user.management.service.SessionService;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.time.Instant;

/**
 * Touches the session's lastActive timestamp for authenticated requests.
 * Runs AFTER JwtAuthenticationFilter (so SecurityContext is populated)
 * and BEFORE RequestLoggingFilter.
 */
@Component
@Order(Ordered.LOWEST_PRECEDENCE - 50)
@RequiredArgsConstructor
public class SessionActivityFilter extends OncePerRequestFilter {

    private final SessionService sessionService;

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String p = request.getRequestURI();
        // No write amplification for public/infra endpoints
        return p.startsWith("/api/auth")
            || p.startsWith("/actuator")
            || p.startsWith("/swagger-ui")
            || p.startsWith("/v3/api-docs");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest req, HttpServletResponse res, FilterChain chain)
            throws ServletException, IOException {

        try {
            chain.doFilter(req, res);
        } finally {
            Authentication auth = SecurityContextHolder.getContext().getAuthentication();
            if (auth != null && auth.isAuthenticated() && !"anonymousUser".equals(auth.getPrincipal())) {
                // Extract bearer token and touch session
                String authz = req.getHeader("Authorization");
                String token = extractBearer(authz);
                if (token != null) {
                    sessionService.touch(token, Instant.now());
                }
            }
        }
    }

    private static String extractBearer(String header) {
        if (header == null) return null;
        if (!header.regionMatches(true, 0, "Bearer ", 0, 7)) return null;
        String v = header.substring(7).trim();
        return v.isEmpty() ? null : v;
    }
}

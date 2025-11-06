package com.app.endl.user.management.util;

import com.app.endl.user.management.model.Session;
import com.app.endl.user.management.repository.SessionRepository;
import com.app.endl.user.management.service.CustomUserDetailsService;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;

/**
 * Extracts Bearer token, authenticates principal, and throttles Session.lastActive updates.
 * If no token is present, the filter is a no-op (so /api/auth/login remains open).
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private static final Duration ACTIVITY_THROTTLE = Duration.ofSeconds(60);

    private final JwtTokenProvider tokenProvider;
    private final CustomUserDetailsService userDetailsService;
    private final SessionRepository sessionRepository;

    @Override
    protected void doFilterInternal(
        HttpServletRequest request,
        HttpServletResponse response,
        FilterChain filterChain
    ) throws ServletException, IOException {

        String token = resolveToken(request);
        if (token != null && tokenProvider.validate(token)) {
            String username = tokenProvider.getUsername(token);
            UserDetails userDetails = userDetailsService.loadUserByUsername(username);

            var auth = new UsernamePasswordAuthenticationToken(
                userDetails, null, userDetails.getAuthorities());
            auth.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
            SecurityContextHolder.getContext().setAuthentication(auth);

            // Bump activity (throttled) but never fail the request on errors
            try {
                Optional<Session> opt = sessionRepository.findByToken(token);
                if (opt.isPresent()) {
                    Session s = opt.get();
                    Instant now = Instant.now();
                    Instant last = s.getLastActive();
                    if (last == null || last.isBefore(now.minus(ACTIVITY_THROTTLE))) {
                        s.setLastActive(now);
                        sessionRepository.save(s);
                    }
                }
            } catch (Exception e) {
                log.debug("Session activity update skipped: {}", e.getMessage());
            }
        }

        filterChain.doFilter(request, response);
    }

    private String resolveToken(HttpServletRequest request) {
        String bearer = request.getHeader("Authorization");
        if (StringUtils.hasText(bearer) && bearer.startsWith("Bearer ")) {
            return bearer.substring(7);
        }
        return null;
    }
}

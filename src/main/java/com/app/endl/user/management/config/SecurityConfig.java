package com.app.endl.user.management.config;

import com.app.endl.user.management.service.CustomUserDetailsService;
import com.app.endl.user.management.util.JwtAuthenticationFilter;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.ProviderManager;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import org.springframework.security.core.authority.mapping.GrantedAuthoritiesMapper; // NEW IMPORT
import org.springframework.security.core.authority.mapping.NullAuthoritiesMapper;   // NEW IMPORT

import java.util.Arrays;
import java.util.List;

@Configuration
@EnableMethodSecurity
@RequiredArgsConstructor
public class SecurityConfig {

    private final JwtAuthenticationFilter jwtAuthenticationFilter;
    private final CustomUserDetailsService customUserDetailsService;

    @Value("${app.cors.allowed-origins:http://localhost:3000}")
    private String allowedOriginsCsv;

    @Bean
    public PasswordEncoder passwordEncoder() { return new BCryptPasswordEncoder(); }

    @Bean
    public GrantedAuthoritiesMapper grantedAuthoritiesMapper() {
        // This mapper does nothing, ensuring we use the roles exactly as they came from CustomUserDetailsService ("ROLE_ADMIN")
        return new NullAuthoritiesMapper();
    }

    @Bean
    public DaoAuthenticationProvider daoAuthenticationProvider(
        CustomUserDetailsService customUserDetailsService, 
        PasswordEncoder encoder,
        GrantedAuthoritiesMapper authoritiesMapper // Injected here
    ) {
        var provider = new DaoAuthenticationProvider();
        provider.setUserDetailsService(customUserDetailsService);
        provider.setPasswordEncoder(encoder);
        // FIX: Set the mapper to resolve the NullPointerException
        provider.setAuthoritiesMapper(authoritiesMapper); 
        return provider;
    }

    @Bean
    public AuthenticationManager authenticationManager(DaoAuthenticationProvider provider) {
        return new ProviderManager(provider);
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        var cfg = new CorsConfiguration();
        var origins = Arrays.stream(allowedOriginsCsv.split(",")).map(String::trim).filter(s -> !s.isBlank()).toList();
        cfg.setAllowedOrigins(origins);
        cfg.setAllowedMethods(List.of("GET","POST","PUT","PATCH","DELETE","OPTIONS"));
        cfg.setAllowedHeaders(List.of("Authorization","Content-Type","X-Requested-With","X-Correlation-Id"));
        cfg.setExposedHeaders(List.of("Authorization","X-Correlation-Id"));
        cfg.setAllowCredentials(false);
        var source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", cfg);
        return source;
    }

    /** Open chain: only auth bootstrap endpoints + actuator + error. */
    @Bean @Order(0)
    public SecurityFilterChain openChain(HttpSecurity http) throws Exception {
        http.securityMatcher(
                "/api/auth/login",
                "/api/auth/signup",
                "/api/auth/verify-email",
                "/api/auth/resend-otp",
                "/api/auth/2fa/**",
                "/actuator/**",
                "/error")
            .cors(c -> c.configurationSource(corsConfigurationSource()))
            .csrf(csrf -> csrf.disable())
            .sessionManagement(sm -> sm.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .headers(h -> h
                .contentSecurityPolicy(csp -> csp.policyDirectives(
                    "default-src 'none'; frame-ancestors 'none'; base-uri 'none'; " +
                    "img-src 'self' data:; style-src 'self' 'unsafe-inline'; font-src 'self' data:; " +
                    "connect-src 'self'; script-src 'self';"))
                .referrerPolicy(r -> r.policy(ReferrerPolicyHeaderWriter.ReferrerPolicy.NO_REFERRER))
                .frameOptions(f -> f.deny())
                .httpStrictTransportSecurity(hsts -> hsts.includeSubDomains(true).preload(true).maxAgeInSeconds(31536000))
            )
            .authorizeHttpRequests(a -> a.anyRequest().permitAll());
        return http.build();
    }

    /** Protected chain: everything else (includes /api/auth/logout & /api/auth/logout/all). */
    @Bean @Order(1)
    public SecurityFilterChain apiChain(HttpSecurity http) throws Exception {
        http.securityMatcher("/**")
            .cors(c -> c.configurationSource(corsConfigurationSource()))
            .csrf(csrf -> csrf.disable())
            .sessionManagement(sm -> sm.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .headers(h -> h
                .contentSecurityPolicy(csp -> csp.policyDirectives(
                    "default-src 'none'; frame-ancestors 'none'; base-uri 'none'; " +
                    "img-src 'self' data:; style-src 'self' 'unsafe-inline'; font-src 'self' data:; " +
                    "connect-src 'self'; script-src 'self';"))
                .referrerPolicy(r -> r.policy(ReferrerPolicyHeaderWriter.ReferrerPolicy.NO_REFERRER))
                .frameOptions(f -> f.deny())
                .httpStrictTransportSecurity(hsts -> hsts.includeSubDomains(true).preload(true).maxAgeInSeconds(31536000))
            )
            .authorizeHttpRequests(a -> a
                .requestMatchers(HttpMethod.GET, "/").permitAll()
                .anyRequest().authenticated()
            )
            .addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class);
        return http.build();
    }
}
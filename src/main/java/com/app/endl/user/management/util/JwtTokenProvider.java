package com.app.endl.user.management.util;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Header;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.SignatureAlgorithm;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Date;
import java.util.Map;

/**
 * Production-ready JWT provider.
 *
 * - Accepts secrets as:
 *   * raw UTF-8 string (recommended in dev)
 *   * "base64:<...>" for standard Base64
 *   * "base64url:<...>" for URL-safe Base64
 * - Enforces HS256 key length. If the provided raw secret is shorter than 32 bytes,
 *   derives a 32-byte key using SHA-256(secret) to satisfy JJWT requirements.
 * - Adds KID header to support future key rotation.
 * - Allows small clock skew when validating.
 */
@Component
public class JwtTokenProvider {

    private static final Logger log = LoggerFactory.getLogger(JwtTokenProvider.class);

    private final String configuredSecret;
    private final long expirationMs;
    private final String kid;

    private SecretKey signingKey;

    public JwtTokenProvider(
            @Value("${app.jwt.secret:}") String secret,
            @Value("${app.jwt.expiration-ms:1800000}") long expirationMs,
            @Value("${app.jwt.kid:primary}") String kid
    ) {
        this.configuredSecret = secret == null ? "" : secret.trim();
        this.expirationMs = expirationMs;
        this.kid = kid;
        this.signingKey = null; // built in @PostConstruct
    }

    @PostConstruct
    void init() {
        if (configuredSecret.isEmpty()) {
            throw new IllegalStateException("app.jwt.secret is missing or blank. " +
                    "Set env JWT_SECRET_KEY or app.jwt.secret in properties.");
        }
        byte[] keyBytes = toKeyBytes(configuredSecret);
        // JJWT requires >= 256-bit for HS256
        if (keyBytes.length < 32) {
            // Deterministically derive a 32-byte key from the provided secret
            keyBytes = sha256(configuredSecret.getBytes(StandardCharsets.UTF_8));
            log.warn("JWT secret shorter than 32 bytes; deriving HS256 key via SHA-256. " +
                     "Provide a >=32-byte secret in production.");
        }
        this.signingKey = Keys.hmacShaKeyFor(keyBytes);

        // Minimal safe visibility in logs (length only)
        log.info("JWT provider initialized: alg=HS256, kid='{}', keyLength={} bytes, expMs={}",
                kid, keyBytes.length, expirationMs);
    }

    private static byte[] toKeyBytes(String configured) {
        if (configured.startsWith("base64:")) {
            String b64 = configured.substring("base64:".length());
            return Decoders.BASE64.decode(b64);
        }
        if (configured.startsWith("base64url:")) {
            String b64u = configured.substring("base64url:".length());
            return Decoders.BASE64URL.decode(b64u);
        }
        return configured.getBytes(StandardCharsets.UTF_8);
    }

    private static byte[] sha256(byte[] input) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            return md.digest(input);
        } catch (NoSuchAlgorithmException e) {
            // Extremely unlikely on any modern JVM
            throw new IllegalStateException("SHA-256 unavailable", e);
        }
    }

    public String generateToken(Authentication authentication) {
        String username = authentication.getName();
        Date now = new Date();
        Date expiry = new Date(now.getTime() + expirationMs);

        return Jwts.builder()
                .setClaims(Map.of()) // room for custom claims later
                .setSubject(username)
                .setIssuedAt(now)
                .setExpiration(expiry)
                .setHeaderParam(Header.TYPE, Header.JWT_TYPE)
                .setHeaderParam("kid", kid)
                .signWith(signingKey, SignatureAlgorithm.HS256)
                .compact();
    }

    public boolean validate(String token) {
        try {
            Jwts.parserBuilder()
                    .setSigningKey(signingKey)
                    .setAllowedClockSkewSeconds(30)
                    .build()
                    .parseClaimsJws(token);
            return true;
        } catch (Exception e) {
            // Do not log token; only the reason
            log.debug("JWT validation failed: {}", e.getMessage());
            return false;
        }
    }

    public String getUsername(String token) {
        Claims claims = Jwts.parserBuilder()
                .setSigningKey(signingKey)
                .setAllowedClockSkewSeconds(30)
                .build()
                .parseClaimsJws(token)
                .getBody();
        return claims.getSubject();
    }
}

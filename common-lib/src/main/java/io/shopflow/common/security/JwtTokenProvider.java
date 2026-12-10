package io.shopflow.common.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.List;
import java.util.Map;

/**
 * Issues and verifies the HS256 access tokens used across ShopFlow.
 *
 * <p>The same signing secret is shared by every service: {@code auth-service} is the only
 * issuer, while the gateway and the downstream services verify tokens locally so that no
 * request has to travel back to {@code auth-service} on the hot path.
 */
public class JwtTokenProvider {

    /** Custom claim holding the authenticated user's roles, e.g. {@code ["ROLE_CUSTOMER"]}. */
    public static final String CLAIM_ROLES = "roles";

    /** Custom claim holding the user's database identifier. */
    public static final String CLAIM_USER_ID = "uid";

    private final SecretKey signingKey;
    private final Duration accessTokenTtl;

    public JwtTokenProvider(String secret, Duration accessTokenTtl) {
        byte[] keyBytes = secret.getBytes(StandardCharsets.UTF_8);
        if (keyBytes.length < 32) {
            throw new IllegalArgumentException(
                    "JWT secret must be at least 32 bytes for HS256, got " + keyBytes.length);
        }
        this.signingKey = Keys.hmacShaKeyFor(keyBytes);
        this.accessTokenTtl = accessTokenTtl;
    }

    /** Builds a signed access token for the given subject. */
    public String issueToken(String subject, Long userId, List<String> roles) {
        Instant now = Instant.now();
        return Jwts.builder()
                .subject(subject)
                .claims(Map.of(CLAIM_USER_ID, userId, CLAIM_ROLES, roles))
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plus(accessTokenTtl)))
                .signWith(signingKey)
                .compact();
    }

    /**
     * Verifies the signature and expiry of a token and returns its claims.
     *
     * @throws InvalidTokenException if the token is malformed, expired or signed with another key
     */
    public Claims parseClaims(String token) {
        try {
            return Jwts.parser()
                    .verifyWith(signingKey)
                    .build()
                    .parseSignedClaims(token)
                    .getPayload();
        } catch (ExpiredJwtException e) {
            throw new InvalidTokenException("Access token has expired", e);
        } catch (JwtException | IllegalArgumentException e) {
            throw new InvalidTokenException("Access token is not valid", e);
        }
    }

    /** @return {@code true} when the token is well formed, unexpired and correctly signed. */
    public boolean isValid(String token) {
        try {
            parseClaims(token);
            return true;
        } catch (InvalidTokenException e) {
            return false;
        }
    }

    @SuppressWarnings("unchecked")
    public List<String> extractRoles(Claims claims) {
        Object raw = claims.get(CLAIM_ROLES);
        if (raw instanceof List<?> list) {
            return list.stream().map(String::valueOf).toList();
        }
        return List.of();
    }

    public Long extractUserId(Claims claims) {
        Object raw = claims.get(CLAIM_USER_ID);
        return raw instanceof Number number ? number.longValue() : null;
    }

    public Duration accessTokenTtl() {
        return accessTokenTtl;
    }
}

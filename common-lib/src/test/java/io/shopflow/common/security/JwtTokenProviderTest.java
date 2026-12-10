package io.shopflow.common.security;

import io.jsonwebtoken.Claims;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class JwtTokenProviderTest {

    private static final String SECRET = "test-secret-that-is-long-enough-for-hs256!!";

    private final JwtTokenProvider provider =
            new JwtTokenProvider(SECRET, Duration.ofMinutes(15));

    @Test
    @DisplayName("round-trips subject, user id and roles through a signed token")
    void issuesAndParsesToken() {
        String token = provider.issueToken("ahmed@example.com", 42L, List.of("ROLE_CUSTOMER"));

        Claims claims = provider.parseClaims(token);

        assertThat(claims.getSubject()).isEqualTo("ahmed@example.com");
        assertThat(provider.extractUserId(claims)).isEqualTo(42L);
        assertThat(provider.extractRoles(claims)).containsExactly("ROLE_CUSTOMER");
    }

    @Test
    @DisplayName("rejects a token signed with a different secret")
    void rejectsForeignSignature() {
        JwtTokenProvider attacker =
                new JwtTokenProvider("a-completely-different-secret-value-32+", Duration.ofMinutes(15));
        String forged = attacker.issueToken("attacker@example.com", 1L, List.of("ROLE_ADMIN"));

        assertThat(provider.isValid(forged)).isFalse();
        assertThatThrownBy(() -> provider.parseClaims(forged))
                .isInstanceOf(InvalidTokenException.class)
                .hasMessageContaining("not valid");
    }

    @Test
    @DisplayName("rejects an expired token")
    void rejectsExpiredToken() {
        JwtTokenProvider shortLived = new JwtTokenProvider(SECRET, Duration.ofSeconds(-1));
        String expired = shortLived.issueToken("ahmed@example.com", 42L, List.of("ROLE_CUSTOMER"));

        assertThatThrownBy(() -> provider.parseClaims(expired))
                .isInstanceOf(InvalidTokenException.class)
                .hasMessageContaining("expired");
    }

    @Test
    @DisplayName("rejects garbage that is not a JWT at all")
    void rejectsMalformedToken() {
        assertThat(provider.isValid("not-a-token")).isFalse();
    }

    @Test
    @DisplayName("refuses a secret too short to be safe for HS256")
    void refusesWeakSecret() {
        assertThatThrownBy(() -> new JwtTokenProvider("short", Duration.ofMinutes(15)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("at least 32 bytes");
    }
}

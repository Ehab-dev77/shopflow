package io.shopflow.gateway.config;

import jakarta.validation.constraints.NotBlank;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.time.Duration;

/**
 * Signing configuration shared with {@code auth-service}. The secret is supplied through the
 * environment ({@code SHOPFLOW_JWT_SECRET}) and never committed.
 */
@Validated
@ConfigurationProperties(prefix = "shopflow.jwt")
public record JwtProperties(
        @NotBlank String secret,
        Duration accessTokenTtl
) {

    public JwtProperties {
        if (accessTokenTtl == null) {
            accessTokenTtl = Duration.ofMinutes(30);
        }
    }
}

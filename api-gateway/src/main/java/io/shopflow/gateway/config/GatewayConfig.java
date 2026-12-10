package io.shopflow.gateway.config;

import io.shopflow.common.security.JwtTokenProvider;
import org.springframework.cloud.gateway.filter.ratelimit.KeyResolver;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.net.InetSocketAddress;
import java.util.Optional;

@Configuration
public class GatewayConfig {

    @Bean
    public JwtTokenProvider jwtTokenProvider(JwtProperties properties) {
        return new JwtTokenProvider(properties.secret(), properties.accessTokenTtl());
    }

    /**
     * Rate limits by authenticated user when a token is present, falling back to the caller's
     * IP address for anonymous traffic such as login attempts.
     */
    @Bean
    public KeyResolver rateLimitKeyResolver() {
        return (ServerWebExchange exchange) -> {
            String user = exchange.getRequest().getHeaders().getFirst("X-User-Name");
            if (user != null && !user.isBlank()) {
                return Mono.just("user:" + user);
            }
            String ip = Optional.ofNullable(exchange.getRequest().getRemoteAddress())
                    .map(InetSocketAddress::getAddress)
                    .map(address -> address.getHostAddress())
                    .orElse("unknown");
            return Mono.just("ip:" + ip);
        };
    }
}

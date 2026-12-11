package io.shopflow.gateway;

import io.shopflow.common.security.JwtTokenProvider;
import io.shopflow.gateway.filter.AuthenticationGatewayFilter;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.cloud.gateway.route.RouteLocator;
import org.springframework.cloud.gateway.filter.ratelimit.KeyResolver;
import org.springframework.test.context.ActiveProfiles;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Checks that the gateway's own configuration is valid: the routes parse, the rate-limiter key
 * resolver exists under the name the YAML refers to, and the JWT filter is wired in. A typo in
 * the route YAML would otherwise only surface at runtime.
 */
@SpringBootTest
@ActiveProfiles("test")
class ApiGatewayApplicationIT {

    @Autowired
    private RouteLocator routeLocator;

    @Autowired
    private AuthenticationGatewayFilter authenticationFilter;

    @Autowired
    private KeyResolver rateLimitKeyResolver;

    @Autowired
    private JwtTokenProvider jwtTokenProvider;

    @Test
    @DisplayName("every declared route is registered and the auth filter is wired")
    void routesAndFiltersLoad() {
        List<String> routeIds = routeLocator.getRoutes()
                .map(route -> route.getId())
                .collectList()
                .block();

        assertThat(routeIds).containsExactlyInAnyOrder(
                "auth-service", "product-service", "order-service", "notification-service");
        assertThat(authenticationFilter).isNotNull();
        assertThat(rateLimitKeyResolver).isNotNull();
        assertThat(jwtTokenProvider).isNotNull();
    }
}

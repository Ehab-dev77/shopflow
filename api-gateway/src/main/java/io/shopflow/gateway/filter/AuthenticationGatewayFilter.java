package io.shopflow.gateway.filter;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.jsonwebtoken.Claims;
import io.shopflow.common.error.ApiError;
import io.shopflow.common.security.InvalidTokenException;
import io.shopflow.common.security.JwtTokenProvider;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.stereotype.Component;
import org.springframework.util.AntPathMatcher;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * Verifies the bearer token at the edge so downstream services never have to.
 *
 * <p>On success the authenticated identity is attached to the forwarded request as headers.
 * Any {@code X-User-*} header that arrived from outside is stripped first, otherwise a client
 * could simply claim to be an administrator.
 */
@Component
public class AuthenticationGatewayFilter implements GlobalFilter, Ordered {

    private static final Logger log = LoggerFactory.getLogger(AuthenticationGatewayFilter.class);

    public static final String HEADER_USER_ID = "X-User-Id";
    public static final String HEADER_USER_NAME = "X-User-Name";
    public static final String HEADER_USER_ROLES = "X-User-Roles";

    /**
     * Routes reachable without a token. The method matters: browsing the catalogue is public,
     * but creating or changing a product is not, and both live under {@code /api/products}.
     * A rule with a {@code null} method matches any method.
     */
    private record PublicRoute(HttpMethod method, String pattern) {

        boolean matches(HttpMethod requestMethod, String path) {
            return (method == null || method.equals(requestMethod))
                    && PATH_MATCHER.match(pattern, path);
        }
    }

    private static final AntPathMatcher PATH_MATCHER = new AntPathMatcher();

    private static final List<PublicRoute> PUBLIC_ROUTES = List.of(
            // Signing in and signing up cannot require being signed in.
            new PublicRoute(HttpMethod.POST, "/api/auth/register"),
            new PublicRoute(HttpMethod.POST, "/api/auth/login"),
            new PublicRoute(HttpMethod.POST, "/api/auth/refresh"),
            // Reading the catalogue is open to anyone; writing to it is admin-only and so is
            // deliberately absent from this list.
            new PublicRoute(HttpMethod.GET, "/api/products"),
            new PublicRoute(HttpMethod.GET, "/api/products/**"),
            // Operational and documentation endpoints.
            new PublicRoute(null, "/actuator/**"),
            new PublicRoute(null, "/*/actuator/**"),
            new PublicRoute(null, "/v3/api-docs/**"),
            new PublicRoute(null, "/*/v3/api-docs/**"),
            new PublicRoute(null, "/swagger-ui/**"),
            new PublicRoute(null, "/*/swagger-ui/**"));

    private final JwtTokenProvider jwtTokenProvider;
    private final ObjectMapper objectMapper;

    public AuthenticationGatewayFilter(JwtTokenProvider jwtTokenProvider, ObjectMapper objectMapper) {
        this.jwtTokenProvider = jwtTokenProvider;
        this.objectMapper = objectMapper;
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        String path = exchange.getRequest().getPath().value();
        HttpMethod method = exchange.getRequest().getMethod();

        if (isPublic(method, path)) {
            // Strip spoofed identity headers even on public routes.
            return chain.filter(exchange.mutate().request(stripIdentityHeaders(exchange)).build());
        }

        String token = extractBearerToken(exchange.getRequest());
        if (token == null) {
            return reject(exchange, "MISSING_TOKEN", "Authorization header with a bearer token is required");
        }

        try {
            Claims claims = jwtTokenProvider.parseClaims(token);
            ServerHttpRequest forwarded = exchange.getRequest().mutate()
                    .headers(headers -> {
                        headers.remove(HEADER_USER_ID);
                        headers.remove(HEADER_USER_NAME);
                        headers.remove(HEADER_USER_ROLES);
                        headers.add(HEADER_USER_ID, String.valueOf(jwtTokenProvider.extractUserId(claims)));
                        headers.add(HEADER_USER_NAME, claims.getSubject());
                        headers.add(HEADER_USER_ROLES, String.join(",", jwtTokenProvider.extractRoles(claims)));
                    })
                    .build();
            return chain.filter(exchange.mutate().request(forwarded).build());
        } catch (InvalidTokenException e) {
            log.debug("Rejected request to {}: {}", path, e.getMessage());
            return reject(exchange, "INVALID_TOKEN", e.getMessage());
        }
    }

    private boolean isPublic(HttpMethod method, String path) {
        return PUBLIC_ROUTES.stream().anyMatch(route -> route.matches(method, path));
    }

    private ServerHttpRequest stripIdentityHeaders(ServerWebExchange exchange) {
        return exchange.getRequest().mutate()
                .headers(headers -> {
                    headers.remove(HEADER_USER_ID);
                    headers.remove(HEADER_USER_NAME);
                    headers.remove(HEADER_USER_ROLES);
                })
                .build();
    }

    private String extractBearerToken(ServerHttpRequest request) {
        String header = request.getHeaders().getFirst(HttpHeaders.AUTHORIZATION);
        if (header == null || !header.startsWith("Bearer ")) {
            return null;
        }
        String token = header.substring(7).trim();
        return token.isEmpty() ? null : token;
    }

    private Mono<Void> reject(ServerWebExchange exchange, String code, String message) {
        exchange.getResponse().setStatusCode(HttpStatus.UNAUTHORIZED);
        exchange.getResponse().getHeaders().setContentType(MediaType.APPLICATION_JSON);

        ApiError error = ApiError.of(
                HttpStatus.UNAUTHORIZED.value(),
                code,
                message,
                exchange.getRequest().getPath().value());

        byte[] body;
        try {
            body = objectMapper.writeValueAsBytes(error);
        } catch (JsonProcessingException e) {
            body = ("{\"error\":\"" + code + "\"}").getBytes(StandardCharsets.UTF_8);
        }
        DataBuffer buffer = exchange.getResponse().bufferFactory().wrap(body);
        return exchange.getResponse().writeWith(Mono.just(buffer));
    }

    @Override
    public int getOrder() {
        // Run before the routing filter so unauthenticated requests never reach a downstream service.
        return -100;
    }
}

package io.shopflow.gateway.filter;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.shopflow.common.security.JwtTokenProvider;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.time.Duration;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The gateway is the one place where a token is turned into an identity, so these cases are the
 * security boundary of the whole platform: a forged token must not pass, and a client must not be
 * able to inject its own identity headers.
 */
class AuthenticationGatewayFilterTest {

    private static final String SECRET = "gateway-unit-test-secret-long-enough!!";

    private final JwtTokenProvider tokenProvider =
            new JwtTokenProvider(SECRET, Duration.ofMinutes(30));

    private final AuthenticationGatewayFilter filter =
            new AuthenticationGatewayFilter(tokenProvider, new ObjectMapper());

    @Test
    @DisplayName("a valid token is translated into identity headers for the downstream service")
    void validTokenAddsIdentityHeaders() {
        String token = tokenProvider.issueToken("ahmed@example.com", 42L, List.of("ROLE_CUSTOMER"));

        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.get("/api/orders")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token));

        CapturingChain chain = new CapturingChain();
        filter.filter(exchange, chain).block();

        HttpHeaders forwarded = chain.forwardedHeaders();
        assertThat(forwarded.getFirst(AuthenticationGatewayFilter.HEADER_USER_ID)).isEqualTo("42");
        assertThat(forwarded.getFirst(AuthenticationGatewayFilter.HEADER_USER_NAME))
                .isEqualTo("ahmed@example.com");
        assertThat(forwarded.getFirst(AuthenticationGatewayFilter.HEADER_USER_ROLES))
                .isEqualTo("ROLE_CUSTOMER");
    }

    @Test
    @DisplayName("identity headers sent by the client are replaced, not trusted")
    void spoofedIdentityHeadersAreOverwritten() {
        String token = tokenProvider.issueToken("ahmed@example.com", 42L, List.of("ROLE_CUSTOMER"));

        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.get("/api/orders")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        // A client trying to promote itself to administrator.
                        .header(AuthenticationGatewayFilter.HEADER_USER_ROLES, "ROLE_ADMIN")
                        .header(AuthenticationGatewayFilter.HEADER_USER_ID, "1"));

        CapturingChain chain = new CapturingChain();
        filter.filter(exchange, chain).block();

        HttpHeaders forwarded = chain.forwardedHeaders();
        assertThat(forwarded.get(AuthenticationGatewayFilter.HEADER_USER_ROLES))
                .as("only the roles from the verified token may be forwarded")
                .containsExactly("ROLE_CUSTOMER");
        assertThat(forwarded.get(AuthenticationGatewayFilter.HEADER_USER_ID))
                .containsExactly("42");
    }

    @Test
    @DisplayName("identity headers are stripped from public routes too")
    void spoofedHeadersStrippedOnPublicRoutes() {
        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.post("/api/auth/login")
                        .header(AuthenticationGatewayFilter.HEADER_USER_NAME, "admin@example.com")
                        .header(AuthenticationGatewayFilter.HEADER_USER_ROLES, "ROLE_ADMIN"));

        CapturingChain chain = new CapturingChain();
        filter.filter(exchange, chain).block();

        HttpHeaders forwarded = chain.forwardedHeaders();
        assertThat(forwarded.getFirst(AuthenticationGatewayFilter.HEADER_USER_NAME)).isNull();
        assertThat(forwarded.getFirst(AuthenticationGatewayFilter.HEADER_USER_ROLES)).isNull();
    }

    @Test
    @DisplayName("a protected route without a token is rejected with 401 and never forwarded")
    void missingTokenIsRejected() {
        MockServerWebExchange exchange =
                MockServerWebExchange.from(MockServerHttpRequest.get("/api/orders"));

        CapturingChain chain = new CapturingChain();
        filter.filter(exchange, chain).block();

        assertThat(exchange.getResponse().getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(chain.called).isFalse();
    }

    @Test
    @DisplayName("a token signed with another key is rejected")
    void forgedTokenIsRejected() {
        JwtTokenProvider attacker =
                new JwtTokenProvider("a-totally-different-secret-32-bytes!!", Duration.ofMinutes(30));
        String forged = attacker.issueToken("attacker@example.com", 1L, List.of("ROLE_ADMIN"));

        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.get("/api/orders")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + forged));

        CapturingChain chain = new CapturingChain();
        filter.filter(exchange, chain).block();

        assertThat(exchange.getResponse().getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(chain.called).isFalse();
    }

    @Test
    @DisplayName("an expired token is rejected")
    void expiredTokenIsRejected() {
        JwtTokenProvider expiredIssuer = new JwtTokenProvider(SECRET, Duration.ofSeconds(-5));
        String expired = expiredIssuer.issueToken("ahmed@example.com", 42L, List.of("ROLE_CUSTOMER"));

        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.get("/api/orders")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + expired));

        CapturingChain chain = new CapturingChain();
        filter.filter(exchange, chain).block();

        assertThat(exchange.getResponse().getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(chain.called).isFalse();
    }

    @Test
    @DisplayName("an Authorization header that is not a bearer token is rejected")
    void nonBearerSchemeIsRejected() {
        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.get("/api/orders")
                        .header(HttpHeaders.AUTHORIZATION, "Basic YWRtaW46YWRtaW4="));

        CapturingChain chain = new CapturingChain();
        filter.filter(exchange, chain).block();

        assertThat(exchange.getResponse().getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(chain.called).isFalse();
    }

    @Test
    @DisplayName("the login and registration routes are reachable without a token")
    void publicRoutesSkipVerification() {
        for (String path : List.of("/api/auth/login", "/api/auth/register")) {
            MockServerWebExchange exchange =
                    MockServerWebExchange.from(MockServerHttpRequest.post(path));

            CapturingChain chain = new CapturingChain();
            filter.filter(exchange, chain).block();

            assertThat(chain.called).as("%s must be public", path).isTrue();
        }
    }

    @Test
    @DisplayName("browsing the catalogue needs no token")
    void catalogueReadsArePublic() {
        for (String path : List.of("/api/products", "/api/products/LAPTOP-DELL-5420")) {
            MockServerWebExchange exchange =
                    MockServerWebExchange.from(MockServerHttpRequest.get(path));

            CapturingChain chain = new CapturingChain();
            filter.filter(exchange, chain).block();

            assertThat(chain.called)
                    .as("GET %s must be reachable without signing in", path)
                    .isTrue();
        }
    }

    @Test
    @DisplayName("writing to the catalogue still needs a token, on the very same path")
    void catalogueWritesAreNotPublic() {
        MockServerWebExchange post =
                MockServerWebExchange.from(MockServerHttpRequest.post("/api/products"));
        CapturingChain postChain = new CapturingChain();
        filter.filter(post, postChain).block();

        assertThat(post.getResponse().getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(postChain.called).isFalse();

        MockServerWebExchange delete = MockServerWebExchange.from(
                MockServerHttpRequest.delete("/api/products/LAPTOP-DELL-5420").build());
        CapturingChain deleteChain = new CapturingChain();
        filter.filter(delete, deleteChain).block();

        assertThat(delete.getResponse().getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(deleteChain.called).isFalse();
    }

    @Test
    @DisplayName("the health endpoint is public for any method")
    void actuatorIsPublic() {
        MockServerWebExchange exchange =
                MockServerWebExchange.from(MockServerHttpRequest.get("/actuator/health"));

        CapturingChain chain = new CapturingChain();
        filter.filter(exchange, chain).block();

        assertThat(chain.called).isTrue();
    }

    /** Records the exchange the filter passed on, or that it passed nothing on at all. */
    private static final class CapturingChain implements GatewayFilterChain {

        private boolean called;
        private ServerWebExchange received;

        @Override
        public Mono<Void> filter(ServerWebExchange exchange) {
            this.called = true;
            this.received = exchange;
            return Mono.empty();
        }

        private HttpHeaders forwardedHeaders() {
            assertThat(called).as("the filter did not forward the request").isTrue();
            return received.getRequest().getHeaders();
        }
    }
}

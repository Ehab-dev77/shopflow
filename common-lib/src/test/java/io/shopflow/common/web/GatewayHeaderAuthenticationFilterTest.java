package io.shopflow.common.web;

import io.shopflow.common.web.GatewayHeaderAuthenticationFilter.AuthenticatedUser;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class GatewayHeaderAuthenticationFilterTest {

    private final GatewayHeaderAuthenticationFilter filter = new GatewayHeaderAuthenticationFilter();

    @AfterEach
    void clearContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    @DisplayName("builds the principal and authorities from the gateway's headers")
    void buildsPrincipalFromHeaders() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/orders");
        request.addHeader(GatewayHeaderAuthenticationFilter.HEADER_USER_ID, "42");
        request.addHeader(GatewayHeaderAuthenticationFilter.HEADER_USER_NAME, "ahmed@example.com");
        request.addHeader(GatewayHeaderAuthenticationFilter.HEADER_USER_ROLES, "ROLE_CUSTOMER,ROLE_ADMIN");

        CapturingFilterChain chain = new CapturingFilterChain();
        filter.doFilter(request, new MockHttpServletResponse(), chain);

        Authentication authentication = chain.authenticationDuringChain;
        assertThat(authentication).isNotNull();

        AuthenticatedUser principal = (AuthenticatedUser) authentication.getPrincipal();
        assertThat(principal.id()).isEqualTo(42L);
        assertThat(principal.email()).isEqualTo("ahmed@example.com");
        assertThat(principal.hasRole("ADMIN")).isTrue();
        assertThat(principal.hasRole("ROLE_CUSTOMER")).isTrue();

        assertThat(authentication.getAuthorities().stream().map(GrantedAuthority::getAuthority))
                .containsExactly("ROLE_CUSTOMER", "ROLE_ADMIN");
    }

    @Test
    @DisplayName("a request with no identity header stays anonymous")
    void noHeadersMeansAnonymous() throws Exception {
        CapturingFilterChain chain = new CapturingFilterChain();

        filter.doFilter(new MockHttpServletRequest("GET", "/api/products"),
                new MockHttpServletResponse(), chain);

        assertThat(chain.authenticationDuringChain).isNull();
    }

    @Test
    @DisplayName("a blank user name is not treated as an identity")
    void blankUserNameIsIgnored() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/orders");
        request.addHeader(GatewayHeaderAuthenticationFilter.HEADER_USER_NAME, "   ");

        CapturingFilterChain chain = new CapturingFilterChain();
        filter.doFilter(request, new MockHttpServletResponse(), chain);

        assertThat(chain.authenticationDuringChain).isNull();
    }

    @Test
    @DisplayName("an identity with no roles is authenticated but holds no authority")
    void identityWithoutRoles() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/orders");
        request.addHeader(GatewayHeaderAuthenticationFilter.HEADER_USER_NAME, "ahmed@example.com");

        CapturingFilterChain chain = new CapturingFilterChain();
        filter.doFilter(request, new MockHttpServletResponse(), chain);

        assertThat(chain.authenticationDuringChain).isNotNull();
        assertThat(chain.authenticationDuringChain.getAuthorities()).isEmpty();
        assertThat(((AuthenticatedUser) chain.authenticationDuringChain.getPrincipal()).hasRole("ADMIN"))
                .isFalse();
    }

    @Test
    @DisplayName("a non-numeric user id does not break the request")
    void malformedUserIdIsTolerated() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/orders");
        request.addHeader(GatewayHeaderAuthenticationFilter.HEADER_USER_ID, "not-a-number");
        request.addHeader(GatewayHeaderAuthenticationFilter.HEADER_USER_NAME, "ahmed@example.com");

        CapturingFilterChain chain = new CapturingFilterChain();
        filter.doFilter(request, new MockHttpServletResponse(), chain);

        AuthenticatedUser principal =
                (AuthenticatedUser) chain.authenticationDuringChain.getPrincipal();
        assertThat(principal.id()).isNull();
        assertThat(principal.email()).isEqualTo("ahmed@example.com");
    }

    @Test
    @DisplayName("the security context is cleared after the request, so it cannot leak to the next one")
    void contextIsClearedAfterRequest() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/orders");
        request.addHeader(GatewayHeaderAuthenticationFilter.HEADER_USER_NAME, "ahmed@example.com");
        request.addHeader(GatewayHeaderAuthenticationFilter.HEADER_USER_ROLES, "ROLE_ADMIN");

        filter.doFilter(request, new MockHttpServletResponse(), new MockFilterChain());

        assertThat(SecurityContextHolder.getContext().getAuthentication())
                .as("threads are pooled, so a leaked context would authenticate the next request")
                .isNull();
    }

    @Test
    @DisplayName("roles are parsed tolerantly: extra spaces and empty entries are dropped")
    void parsesRolesTolerantly() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/orders");
        request.addHeader(GatewayHeaderAuthenticationFilter.HEADER_USER_NAME, "ahmed@example.com");
        request.addHeader(GatewayHeaderAuthenticationFilter.HEADER_USER_ROLES, " ROLE_CUSTOMER , ,ROLE_ADMIN ");

        CapturingFilterChain chain = new CapturingFilterChain();
        filter.doFilter(request, new MockHttpServletResponse(), chain);

        assertThat(chain.authenticationDuringChain.getAuthorities()
                .stream().map(GrantedAuthority::getAuthority).toList())
                .isEqualTo(List.of("ROLE_CUSTOMER", "ROLE_ADMIN"));
    }

    /** Captures the authentication as it stood while the chain was being invoked. */
    private static final class CapturingFilterChain extends MockFilterChain {

        private Authentication authenticationDuringChain;

        @Override
        public void doFilter(jakarta.servlet.ServletRequest request,
                            jakarta.servlet.ServletResponse response) {
            this.authenticationDuringChain = SecurityContextHolder.getContext().getAuthentication();
        }
    }
}

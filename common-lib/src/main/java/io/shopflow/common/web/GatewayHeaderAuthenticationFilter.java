package io.shopflow.common.web;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Arrays;
import java.util.List;

/**
 * Rebuilds the authenticated principal from the headers the API gateway attaches after it has
 * verified the access token, so each downstream service enforces roles without re-parsing JWTs.
 *
 * <p>This is safe only because the services are not reachable from outside the cluster and the
 * gateway strips any {@code X-User-*} header that arrives from a client. In a zero-trust setup
 * each service would verify the token itself instead; that trade-off is documented in the README.
 */
public class GatewayHeaderAuthenticationFilter extends OncePerRequestFilter {

    public static final String HEADER_USER_ID = "X-User-Id";
    public static final String HEADER_USER_NAME = "X-User-Name";
    public static final String HEADER_USER_ROLES = "X-User-Roles";

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {

        String username = request.getHeader(HEADER_USER_NAME);

        if (username != null && !username.isBlank()
                && SecurityContextHolder.getContext().getAuthentication() == null) {

            List<SimpleGrantedAuthority> authorities = parseRoles(request.getHeader(HEADER_USER_ROLES));

            AuthenticatedUser principal = new AuthenticatedUser(
                    parseUserId(request.getHeader(HEADER_USER_ID)),
                    username,
                    authorities.stream().map(SimpleGrantedAuthority::getAuthority).toList());

            UsernamePasswordAuthenticationToken authentication =
                    new UsernamePasswordAuthenticationToken(principal, null, authorities);

            SecurityContextHolder.getContext().setAuthentication(authentication);
        }

        try {
            filterChain.doFilter(request, response);
        } finally {
            // The context is thread-bound and threads are pooled, so it must not leak.
            SecurityContextHolder.clearContext();
        }
    }

    private List<SimpleGrantedAuthority> parseRoles(String header) {
        if (header == null || header.isBlank()) {
            return List.of();
        }
        return Arrays.stream(header.split(","))
                .map(String::trim)
                .filter(role -> !role.isEmpty())
                .map(SimpleGrantedAuthority::new)
                .toList();
    }

    private Long parseUserId(String header) {
        try {
            return header == null ? null : Long.valueOf(header.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /** The identity a downstream service sees, injectable with {@code @AuthenticationPrincipal}. */
    public record AuthenticatedUser(Long id, String email, List<String> roles) {

        public boolean hasRole(String role) {
            return roles.contains(role.startsWith("ROLE_") ? role : "ROLE_" + role);
        }
    }
}

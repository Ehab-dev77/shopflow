package io.shopflow.auth.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.shopflow.common.security.JwtTokenProvider;
import io.shopflow.common.web.JsonSecurityErrorHandlers;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
public class SecurityConfig {

    @Bean
    public JwtTokenProvider jwtTokenProvider(JwtProperties properties) {
        return new JwtTokenProvider(properties.secret(), properties.accessTokenTtl());
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        // Cost 12: noticeably slower than the default 10, which is the point for password hashing.
        return new BCryptPasswordEncoder(12);
    }

    /**
     * {@code auth-service} is reached only through the gateway and holds no session state, so
     * CSRF protection and the servlet session are both switched off. Authorisation of the
     * registration and login endpoints is the business logic itself, not a filter.
     */
    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http, ObjectMapper objectMapper)
            throws Exception {
        return http
                .csrf(csrf -> csrf.disable())
                .sessionManagement(session ->
                        session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(HttpMethod.POST, "/api/auth/register", "/api/auth/login").permitAll()
                        .requestMatchers("/actuator/**", "/v3/api-docs/**", "/swagger-ui/**",
                                "/swagger-ui.html").permitAll()
                        .anyRequest().denyAll())
                .exceptionHandling(handling -> handling
                        .authenticationEntryPoint(
                                JsonSecurityErrorHandlers.unauthorizedEntryPoint(objectMapper))
                        .accessDeniedHandler(
                                JsonSecurityErrorHandlers.forbiddenHandler(objectMapper)))
                .httpBasic(basic -> basic.disable())
                .formLogin(form -> form.disable())
                .build();
    }
}

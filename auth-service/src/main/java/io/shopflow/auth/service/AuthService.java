package io.shopflow.auth.service;

import io.shopflow.auth.domain.Role;
import io.shopflow.auth.domain.User;
import io.shopflow.auth.domain.UserRepository;
import io.shopflow.auth.dto.AuthResponse;
import io.shopflow.auth.dto.LoginRequest;
import io.shopflow.auth.dto.RegisterRequest;
import io.shopflow.common.security.JwtTokenProvider;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Set;

@Service
public class AuthService {

    private static final Logger log = LoggerFactory.getLogger(AuthService.class);

    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenProvider tokenProvider;

    public AuthService(UserRepository users,
                       PasswordEncoder passwordEncoder,
                       JwtTokenProvider tokenProvider) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.tokenProvider = tokenProvider;
    }

    /**
     * Creates a customer account and returns a token so the caller is signed in straight away.
     *
     * @throws EmailAlreadyRegisteredException if the email is taken
     */
    @Transactional
    public AuthResponse register(RegisterRequest request) {
        String email = normalise(request.email());

        if (users.existsByEmailIgnoreCase(email)) {
            throw new EmailAlreadyRegisteredException(email);
        }

        User user = User.register(
                email,
                passwordEncoder.encode(request.password()),
                request.fullName().trim(),
                Set.of(Role.CUSTOMER));

        User saved = users.save(user);
        log.info("Registered user id={}", saved.getId());

        return issueTokenFor(saved);
    }

    /**
     * Verifies credentials and returns a fresh access token.
     *
     * @throws InvalidCredentialsException if the email is unknown or the password does not match
     * @throws AccountDisabledException    if the account exists but has been disabled
     */
    @Transactional(readOnly = true)
    public AuthResponse login(LoginRequest request) {
        User user = users.findByEmailIgnoreCase(normalise(request.email()))
                .orElseThrow(InvalidCredentialsException::new);

        if (!passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            log.info("Failed login attempt for user id={}", user.getId());
            throw new InvalidCredentialsException();
        }

        if (!user.isEnabled()) {
            throw new AccountDisabledException();
        }

        return issueTokenFor(user);
    }

    private AuthResponse issueTokenFor(User user) {
        List<String> authorities = user.getRoles().stream().map(Role::authority).sorted().toList();

        String token = tokenProvider.issueToken(user.getEmail(), user.getId(), authorities);

        return AuthResponse.bearer(
                token,
                tokenProvider.accessTokenTtl().toSeconds(),
                new AuthResponse.UserSummary(
                        user.getId(), user.getEmail(), user.getFullName(), authorities));
    }

    private String normalise(String email) {
        return email == null ? "" : email.trim().toLowerCase();
    }
}

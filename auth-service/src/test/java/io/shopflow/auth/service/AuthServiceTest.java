package io.shopflow.auth.service;

import io.shopflow.auth.domain.Role;
import io.shopflow.auth.domain.User;
import io.shopflow.auth.domain.UserRepository;
import io.shopflow.auth.dto.AuthResponse;
import io.shopflow.auth.dto.LoginRequest;
import io.shopflow.auth.dto.RegisterRequest;
import io.shopflow.common.security.JwtTokenProvider;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Duration;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private UserRepository users;

    private AuthService authService;
    private PasswordEncoder passwordEncoder;

    @BeforeEach
    void setUp() {
        // Cost 4 keeps the unit tests fast; production uses 12.
        passwordEncoder = new BCryptPasswordEncoder(4);
        JwtTokenProvider tokenProvider = new JwtTokenProvider(
                "unit-test-secret-that-is-long-enough-ok", Duration.ofMinutes(30));
        authService = new AuthService(users, passwordEncoder, tokenProvider);
    }

    @Test
    @DisplayName("registration stores a hashed password, never the plaintext")
    void registrationHashesPassword() {
        when(users.existsByEmailIgnoreCase("ahmed@example.com")).thenReturn(false);
        when(users.save(any(User.class))).thenAnswer(invocation -> {
            User user = invocation.getArgument(0);
            ReflectionTestUtils.setField(user, "id", 1L);
            return user;
        });

        authService.register(new RegisterRequest("Ahmed@Example.com ", "SecurePass123", "Ahmed Ehab"));

        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(users).save(captor.capture());
        User saved = captor.getValue();

        assertThat(saved.getPasswordHash()).isNotEqualTo("SecurePass123");
        assertThat(passwordEncoder.matches("SecurePass123", saved.getPasswordHash())).isTrue();
        assertThat(saved.getEmail()).isEqualTo("ahmed@example.com");
        assertThat(saved.getRoles()).containsExactly(Role.CUSTOMER);
    }

    @Test
    @DisplayName("registration returns a token carrying the new user's role")
    void registrationReturnsToken() {
        when(users.existsByEmailIgnoreCase("ahmed@example.com")).thenReturn(false);
        when(users.save(any(User.class))).thenAnswer(invocation -> {
            User user = invocation.getArgument(0);
            ReflectionTestUtils.setField(user, "id", 7L);
            return user;
        });

        AuthResponse response =
                authService.register(new RegisterRequest("ahmed@example.com", "SecurePass123", "Ahmed"));

        assertThat(response.tokenType()).isEqualTo("Bearer");
        assertThat(response.accessToken()).isNotBlank();
        assertThat(response.expiresIn()).isEqualTo(1800L);
        assertThat(response.user().roles()).containsExactly("ROLE_CUSTOMER");
        assertThat(response.user().id()).isEqualTo(7L);
    }

    @Test
    @DisplayName("a duplicate email is rejected before anything is written")
    void rejectsDuplicateEmail() {
        when(users.existsByEmailIgnoreCase("taken@example.com")).thenReturn(true);

        assertThatThrownBy(() ->
                authService.register(new RegisterRequest("taken@example.com", "SecurePass123", "Someone")))
                .isInstanceOf(EmailAlreadyRegisteredException.class);

        verify(users, never()).save(any());
    }

    @Test
    @DisplayName("login succeeds with the correct password")
    void loginSucceeds() {
        when(users.findByEmailIgnoreCase("ahmed@example.com"))
                .thenReturn(Optional.of(storedUser("SecurePass123", true)));

        AuthResponse response = authService.login(new LoginRequest("ahmed@example.com", "SecurePass123"));

        assertThat(response.accessToken()).isNotBlank();
        assertThat(response.user().email()).isEqualTo("ahmed@example.com");
    }

    @Test
    @DisplayName("login fails on a wrong password")
    void loginRejectsWrongPassword() {
        when(users.findByEmailIgnoreCase("ahmed@example.com"))
                .thenReturn(Optional.of(storedUser("SecurePass123", true)));

        assertThatThrownBy(() -> authService.login(new LoginRequest("ahmed@example.com", "WrongPass999")))
                .isInstanceOf(InvalidCredentialsException.class);
    }

    @Test
    @DisplayName("an unknown email fails the same way as a wrong password, so accounts cannot be enumerated")
    void loginRejectsUnknownEmailIdentically() {
        when(users.findByEmailIgnoreCase("nobody@example.com")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> authService.login(new LoginRequest("nobody@example.com", "whatever12")))
                .isInstanceOf(InvalidCredentialsException.class)
                .hasMessage("Email or password is incorrect");
    }

    @Test
    @DisplayName("a disabled account cannot sign in even with the right password")
    void loginRejectsDisabledAccount() {
        when(users.findByEmailIgnoreCase("ahmed@example.com"))
                .thenReturn(Optional.of(storedUser("SecurePass123", false)));

        assertThatThrownBy(() -> authService.login(new LoginRequest("ahmed@example.com", "SecurePass123")))
                .isInstanceOf(AccountDisabledException.class);
    }

    private User storedUser(String plaintextPassword, boolean enabled) {
        User user = User.register(
                "ahmed@example.com",
                passwordEncoder.encode(plaintextPassword),
                "Ahmed Ehab",
                Set.of(Role.CUSTOMER));
        ReflectionTestUtils.setField(user, "id", 1L);
        if (!enabled) {
            user.disable();
        }
        return user;
    }
}

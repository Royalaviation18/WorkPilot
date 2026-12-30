package com.workpilot.identity.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.workpilot.common.exception.ApiException;
import com.workpilot.identity.api.dto.AuthResponse;
import com.workpilot.identity.api.dto.ChangePasswordRequest;
import com.workpilot.identity.api.dto.LoginRequest;
import com.workpilot.identity.api.dto.RefreshTokenRequest;
import com.workpilot.identity.api.dto.RegisterRequest;
import com.workpilot.identity.api.dto.UpdateProfileRequest;
import com.workpilot.identity.api.dto.UserProfileResponse;
import com.workpilot.identity.config.JwtProperties;
import com.workpilot.identity.domain.RefreshToken;
import com.workpilot.identity.domain.User;
import com.workpilot.identity.repository.RefreshTokenRepository;
import com.workpilot.identity.repository.UserRepository;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private RefreshTokenRepository refreshTokenRepository;

    @Mock
    private JwtService jwtService;

    private PasswordEncoder passwordEncoder;
    private AuthService authService;

    @BeforeEach
    void setUp() {
        passwordEncoder = new BCryptPasswordEncoder();
        JwtProperties properties = new JwtProperties(
                "test-only-jwt-secret-key-at-least-32-bytes-long",
                "workpilot-api",
                Duration.ofMinutes(15),
                Duration.ofDays(7)
        );
        authService = new AuthService(
                userRepository,
                refreshTokenRepository,
                passwordEncoder,
                jwtService,
                properties
        );
    }

    @Test
    void registerNormalizesEmailHashesPasswordAndStoresHashedRefreshToken() {
        when(userRepository.existsByEmail("alice@example.com")).thenReturn(false);
        when(userRepository.saveAndFlush(any(User.class))).thenAnswer(invocation -> {
            User saved = invocation.getArgument(0);
            ReflectionTestUtils.setField(saved, "id", UUID.randomUUID());
            ReflectionTestUtils.setField(saved, "createdAt", Instant.now());
            return saved;
        });
        when(jwtService.generateAccessToken(any(User.class), any(Instant.class))).thenReturn("access-jwt");
        when(jwtService.accessTokenTtlSeconds()).thenReturn(900L);

        AuthResponse response = authService.register(
                new RegisterRequest("  Alice@Example.com ", "Alice Smith", "StrongPass123!")
        );

        assertThat(response.tokenType()).isEqualTo("Bearer");
        assertThat(response.accessToken()).isEqualTo("access-jwt");
        assertThat(response.expiresInSeconds()).isEqualTo(900L);
        assertThat(response.refreshToken()).isNotBlank();
        assertThat(response.user().email()).isEqualTo("alice@example.com");
        assertThat(response.user().fullName()).isEqualTo("Alice Smith");

        ArgumentCaptor<User> userCaptor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).saveAndFlush(userCaptor.capture());
        assertThat(passwordEncoder.matches("StrongPass123!", userCaptor.getValue().getPasswordHash())).isTrue();

        ArgumentCaptor<RefreshToken> tokenCaptor = ArgumentCaptor.forClass(RefreshToken.class);
        verify(refreshTokenRepository).save(tokenCaptor.capture());
        assertThat(tokenCaptor.getValue().getTokenHash())
                .hasSize(64)
                .isNotEqualTo(response.refreshToken());
    }

    @Test
    void registerRejectsDuplicateEmailWithConflict() {
        when(userRepository.existsByEmail("alice@example.com")).thenReturn(true);

        assertThatThrownBy(() -> authService.register(
                new RegisterRequest("alice@example.com", "Alice", "StrongPass123!")
        ))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> assertThat(((ApiException) ex).getStatus()).isEqualTo(HttpStatus.CONFLICT));
    }

    @Test
    void loginRejectsInvalidPassword() {
        User user = new User("alice@example.com", "Alice", passwordEncoder.encode("CorrectPass123!"));
        when(userRepository.findByEmail("alice@example.com")).thenReturn(Optional.of(user));

        assertThatThrownBy(() -> authService.login(new LoginRequest("alice@example.com", "WrongPass")))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> assertThat(((ApiException) ex).getStatus()).isEqualTo(HttpStatus.UNAUTHORIZED));
    }

    @Test
    void refreshRotatesActiveTokenAndRevokesOldOne() {
        User user = new User("alice@example.com", "Alice", passwordEncoder.encode("CorrectPass123!"));
        ReflectionTestUtils.setField(user, "id", UUID.randomUUID());

        RefreshToken existing = new RefreshToken(user, "hashed-token", Instant.now().plusSeconds(3600));
        when(refreshTokenRepository.findByTokenHash(any())).thenReturn(Optional.of(existing));
        when(jwtService.generateAccessToken(eq(user), any(Instant.class))).thenReturn("rotated-jwt");
        when(jwtService.accessTokenTtlSeconds()).thenReturn(900L);

        AuthResponse response = authService.refresh(new RefreshTokenRequest("raw-refresh-token"));

        assertThat(existing.getRevokedAt()).isNotNull();
        assertThat(response.accessToken()).isEqualTo("rotated-jwt");
        assertThat(response.refreshToken()).isNotBlank();
    }

    @Test
    void refreshRejectsExpiredToken() {
        User user = new User("alice@example.com", "Alice", passwordEncoder.encode("CorrectPass123!"));
        RefreshToken expired = new RefreshToken(user, "hashed-token", Instant.now().minusSeconds(60));
        when(refreshTokenRepository.findByTokenHash(any())).thenReturn(Optional.of(expired));

        assertThatThrownBy(() -> authService.refresh(new RefreshTokenRequest("raw-refresh-token")))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> assertThat(((ApiException) ex).getStatus()).isEqualTo(HttpStatus.UNAUTHORIZED));
    }

    @Test
    void updateProfileTrimsAndPersistsFullName() {
        UUID userId = UUID.randomUUID();
        User user = new User("alice@example.com", "Alice", passwordEncoder.encode("CorrectPass123!"));
        ReflectionTestUtils.setField(user, "id", userId);
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));

        UserProfileResponse response = authService.updateProfile(userId, new UpdateProfileRequest("  Alice Updated  "));

        assertThat(response.fullName()).isEqualTo("Alice Updated");
    }

    @Test
    void changePasswordVerifiesCurrentPasswordAndEncodesNewPassword() {
        UUID userId = UUID.randomUUID();
        User user = new User("alice@example.com", "Alice", passwordEncoder.encode("OldPass123!"));
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));

        assertThatThrownBy(() -> authService.changePassword(userId, new ChangePasswordRequest("WrongPass!", "NewPass123!")))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> assertThat(((ApiException) ex).getStatus()).isEqualTo(HttpStatus.BAD_REQUEST));

        authService.changePassword(userId, new ChangePasswordRequest("OldPass123!", "NewPass123!"));
        assertThat(passwordEncoder.matches("NewPass123!", user.getPasswordHash())).isTrue();
    }
}

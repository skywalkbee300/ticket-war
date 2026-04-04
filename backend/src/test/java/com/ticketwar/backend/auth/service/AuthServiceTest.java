package com.ticketwar.backend.auth.service;

import static com.ticketwar.backend.support.DomainFixtures.user;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ticketwar.backend.auth.dto.LoginRequestDto;
import com.ticketwar.backend.auth.dto.SignupRequestDto;
import com.ticketwar.backend.auth.exception.AuthErrorCode;
import com.ticketwar.backend.global.exception.BusinessException;
import com.ticketwar.backend.global.security.Role;
import com.ticketwar.backend.global.security.jwt.JwtProperties;
import com.ticketwar.backend.global.security.jwt.JwtTokenProvider;
import com.ticketwar.backend.user.entity.User;
import com.ticketwar.backend.user.repository.UserRepository;
import java.time.Duration;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

  @Mock private UserRepository userRepository;
  @Mock private PasswordEncoder passwordEncoder;
  @Mock private JwtTokenProvider jwtTokenProvider;
  @Mock private RefreshTokenStore refreshTokenStore;
  @Mock private AccessTokenBlacklistStore accessTokenBlacklistStore;

  private AuthService authService;
  private JwtProperties jwtProperties;

  @BeforeEach
  void setUp() {
    jwtProperties = new JwtProperties();
    jwtProperties.setAccessTokenExpirationSeconds(3600L);
    jwtProperties.setRefreshTokenExpirationSeconds(1209600L);
    jwtProperties.setRefreshTokenCookieName("refresh_token");
    jwtProperties.setRefreshTokenCookieSecure(false);
    jwtProperties.setRefreshTokenCookieSameSite("Lax");
    jwtProperties.setSecret("change-this-to-at-least-32-bytes-secret-key");

    authService =
        new AuthService(
            userRepository,
            passwordEncoder,
            jwtTokenProvider,
            jwtProperties,
            refreshTokenStore,
            accessTokenBlacklistStore);
  }

  @Test
  void login_shouldIssueTokens_andPersistRefreshJti() {
    User existingUser = user(1L, "user@test.com", "encoded", Role.USER);
    when(userRepository.findByEmail("user@test.com")).thenReturn(Optional.of(existingUser));
    when(passwordEncoder.matches("Passw0rd!", "encoded")).thenReturn(true);
    when(jwtTokenProvider.generateAccessToken(1L, Role.USER)).thenReturn("access-token");
    when(jwtTokenProvider.generateRefreshToken(1L)).thenReturn("refresh-token");
    when(jwtTokenProvider.getJti("refresh-token")).thenReturn("refresh-jti");
    when(jwtTokenProvider.getUserId("refresh-token")).thenReturn(1L);

    AuthService.LoginResult result =
        authService.login(new LoginRequestDto("user@test.com", "Passw0rd!"));

    assertEquals("access-token", result.response().accessToken());
    assertEquals("Bearer", result.response().tokenType());
    assertEquals(3600L, result.response().expiresIn());
    assertEquals("refresh-token", result.refreshToken());
    verify(refreshTokenStore).save("refresh-jti", 1L, Duration.ofSeconds(1209600L));
  }

  @Test
  void login_shouldThrowInvalidCredentials_whenPasswordMismatch() {
    User existingUser = user(1L, "user@test.com", "encoded", Role.USER);
    when(userRepository.findByEmail("user@test.com")).thenReturn(Optional.of(existingUser));
    when(passwordEncoder.matches(anyString(), anyString())).thenReturn(false);

    BusinessException exception =
        assertThrows(
            BusinessException.class,
            () -> authService.login(new LoginRequestDto("user@test.com", "wrong-password")));
    assertEquals(AuthErrorCode.INVALID_CREDENTIALS, exception.getErrorCode());
  }

  @Test
  void refresh_shouldRotateRefreshToken_whenTokenIsValid() {
    User existingUser = user(1L, "user@test.com", "encoded", Role.USER);

    when(jwtTokenProvider.validateToken("old-refresh")).thenReturn(true);
    when(jwtTokenProvider.isRefreshToken("old-refresh")).thenReturn(true);
    when(jwtTokenProvider.getJti("old-refresh")).thenReturn("old-jti");
    when(jwtTokenProvider.getUserId("old-refresh")).thenReturn(1L);
    when(refreshTokenStore.findUserIdByJti("old-jti")).thenReturn(1L);
    when(userRepository.findById(1L)).thenReturn(Optional.of(existingUser));
    when(jwtTokenProvider.generateAccessToken(1L, Role.USER)).thenReturn("new-access");
    when(jwtTokenProvider.generateRefreshToken(1L)).thenReturn("new-refresh");
    when(jwtTokenProvider.getJti("new-refresh")).thenReturn("new-jti");
    when(jwtTokenProvider.getUserId("new-refresh")).thenReturn(1L);

    AuthService.RefreshTokenResult result = authService.refresh("old-refresh");

    assertEquals("new-access", result.response().accessToken());
    assertEquals("new-refresh", result.refreshToken());
    verify(refreshTokenStore).delete("old-jti");
    verify(refreshTokenStore).save("new-jti", 1L, Duration.ofSeconds(1209600L));
  }

  @Test
  void refresh_shouldThrow_whenStoredJtiOwnerMismatch() {
    when(jwtTokenProvider.validateToken("refresh")).thenReturn(true);
    when(jwtTokenProvider.isRefreshToken("refresh")).thenReturn(true);
    when(jwtTokenProvider.getJti("refresh")).thenReturn("jti-1");
    when(jwtTokenProvider.getUserId("refresh")).thenReturn(1L);
    when(refreshTokenStore.findUserIdByJti("jti-1")).thenReturn(2L);

    BusinessException exception =
        assertThrows(BusinessException.class, () -> authService.refresh("refresh"));
    assertEquals(AuthErrorCode.INVALID_REFRESH_TOKEN, exception.getErrorCode());
    verify(refreshTokenStore, never()).delete(anyString());
  }

  @Test
  void logout_shouldDeleteRefreshToken_andBlacklistAccessToken() {
    when(jwtTokenProvider.validateToken("refresh-token")).thenReturn(true);
    when(jwtTokenProvider.isRefreshToken("refresh-token")).thenReturn(true);
    when(jwtTokenProvider.getJti("refresh-token")).thenReturn("refresh-jti");

    when(jwtTokenProvider.validateToken("access-token")).thenReturn(true);
    when(jwtTokenProvider.isAccessToken("access-token")).thenReturn(true);
    when(jwtTokenProvider.getJti("access-token")).thenReturn("access-jti");
    when(jwtTokenProvider.getRemainingValiditySeconds("access-token")).thenReturn(120L);

    authService.logout("refresh-token", "access-token");

    verify(refreshTokenStore).delete("refresh-jti");
    verify(accessTokenBlacklistStore).blacklist("access-jti", Duration.ofSeconds(120L));
  }

  @Test
  void signup_shouldThrowDuplicateEmail_whenEmailExists() {
    when(userRepository.existsByEmail("dup@test.com")).thenReturn(true);

    BusinessException exception =
        assertThrows(
            BusinessException.class,
            () -> authService.signup(new SignupRequestDto("dup@test.com", "Passw0rd!")));
    assertEquals(AuthErrorCode.DUPLICATE_EMAIL, exception.getErrorCode());
  }

  @Test
  void signup_shouldCreateUser_whenEmailIsNew() {
    when(userRepository.existsByEmail("new@test.com")).thenReturn(false);
    when(passwordEncoder.encode("Passw0rd!")).thenReturn("encoded-password");
    when(userRepository.save(any(User.class)))
        .thenAnswer(
            invocation -> {
              User saved = invocation.getArgument(0);
              org.springframework.test.util.ReflectionTestUtils.setField(saved, "id", 99L);
              return saved;
            });

    var response = authService.signup(new SignupRequestDto("new@test.com", "Passw0rd!"));

    assertEquals(99L, response.userId());
    assertEquals("new@test.com", response.email());
    assertEquals("USER", response.role());
    verify(userRepository).save(any(User.class));
  }

  @Test
  void logout_shouldIgnoreAccessBlacklist_whenAccessTokenInvalid() {
    when(jwtTokenProvider.validateToken("access-token")).thenReturn(false);

    authService.logout(null, "access-token");

    verify(accessTokenBlacklistStore, never()).blacklist(anyString(), any());
  }

  @Test
  void refresh_shouldThrow_whenTokenBlank() {
    BusinessException exception =
        assertThrows(BusinessException.class, () -> authService.refresh("  "));
    assertEquals(AuthErrorCode.INVALID_REFRESH_TOKEN, exception.getErrorCode());
    verify(userRepository, never()).findById(anyLong());
  }
}

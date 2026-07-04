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

import com.ticketwar.backend.account.entity.LegalDocument;
import com.ticketwar.backend.account.entity.LegalDocumentType;
import com.ticketwar.backend.account.entity.UserAgreementConsent;
import com.ticketwar.backend.account.exception.AccountErrorCode;
import com.ticketwar.backend.account.repository.LegalDocumentRepository;
import com.ticketwar.backend.account.repository.UserAgreementConsentRepository;
import com.ticketwar.backend.auth.dto.LoginRequestDto;
import com.ticketwar.backend.auth.dto.SignupRequestDto;
import com.ticketwar.backend.auth.exception.AuthErrorCode;
import com.ticketwar.backend.global.exception.BusinessException;
import com.ticketwar.backend.global.security.Role;
import com.ticketwar.backend.global.security.jwt.JwtProperties;
import com.ticketwar.backend.global.security.jwt.JwtTokenProvider;
import com.ticketwar.backend.user.entity.User;
import com.ticketwar.backend.user.repository.UserRepository;
import java.lang.reflect.Constructor;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

  private static final Clock FIXED_CLOCK =
      Clock.fixed(Instant.parse("2026-07-01T00:00:00Z"), ZoneOffset.UTC);

  @Mock private UserRepository userRepository;
  @Mock private PasswordEncoder passwordEncoder;
  @Mock private JwtTokenProvider jwtTokenProvider;
  @Mock private RefreshTokenStore refreshTokenStore;
  @Mock private AccessTokenBlacklistStore accessTokenBlacklistStore;
  @Mock private LegalDocumentRepository legalDocumentRepository;
  @Mock private UserAgreementConsentRepository userAgreementConsentRepository;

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
            accessTokenBlacklistStore,
            legalDocumentRepository,
            userAgreementConsentRepository,
            FIXED_CLOCK);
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
  void login_shouldThrow_whenAccountInactive() {
    User existingUser = user(1L, "user@test.com", "encoded", Role.USER);
    existingUser.deactivate("user requested", java.time.OffsetDateTime.now());
    when(userRepository.findByEmail("user@test.com")).thenReturn(Optional.of(existingUser));

    BusinessException exception =
        assertThrows(
            BusinessException.class,
            () -> authService.login(new LoginRequestDto("user@test.com", "Passw0rd!")));

    assertEquals(AccountErrorCode.ACCOUNT_INACTIVE, exception.getErrorCode());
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
            () ->
                authService.signup(
                    new SignupRequestDto("dup@test.com", "Passw0rd!", true, true, false)));
    assertEquals(AuthErrorCode.DUPLICATE_EMAIL, exception.getErrorCode());
  }

  @Test
  void signup_shouldCreateUser_whenEmailIsNew() {
    when(userRepository.existsByEmail("new@test.com")).thenReturn(false);
    when(passwordEncoder.encode("Passw0rd!")).thenReturn("encoded-password");
    when(legalDocumentRepository.findByActiveTrueOrderByDocumentTypeAscEffectiveAtDesc())
        .thenReturn(
            List.of(
                legalDocument(LegalDocumentType.TERMS_OF_SERVICE, true),
                legalDocument(LegalDocumentType.TERMS_OF_SERVICE, true),
                legalDocument(LegalDocumentType.PRIVACY_POLICY, true),
                legalDocument(LegalDocumentType.MARKETING_NOTICE, false)));
    when(userRepository.save(any(User.class)))
        .thenAnswer(
            invocation -> {
              User saved = invocation.getArgument(0);
              org.springframework.test.util.ReflectionTestUtils.setField(saved, "id", 99L);
              return saved;
            });

    var response =
        authService.signup(new SignupRequestDto("new@test.com", "Passw0rd!", true, true, true));

    assertEquals(99L, response.userId());
    assertEquals("new@test.com", response.email());
    assertEquals("USER", response.role());
    verify(userRepository).save(any(User.class));
    ArgumentCaptor<UserAgreementConsent> consentCaptor =
        ArgumentCaptor.forClass(UserAgreementConsent.class);
    verify(userAgreementConsentRepository, org.mockito.Mockito.times(3))
        .save(consentCaptor.capture());
    assertEquals(
        List.of(
            LegalDocumentType.TERMS_OF_SERVICE,
            LegalDocumentType.PRIVACY_POLICY,
            LegalDocumentType.MARKETING_NOTICE),
        consentCaptor.getAllValues().stream().map(UserAgreementConsent::getDocumentType).toList());
    assertEquals(
        List.of(
            OffsetDateTime.now(FIXED_CLOCK),
            OffsetDateTime.now(FIXED_CLOCK),
            OffsetDateTime.now(FIXED_CLOCK)),
        consentCaptor.getAllValues().stream().map(UserAgreementConsent::getAgreedAt).toList());
  }

  @Test
  void signup_shouldThrow_whenRequiredAgreementMissing() {
    when(userRepository.existsByEmail("new@test.com")).thenReturn(false);

    BusinessException exception =
        assertThrows(
            BusinessException.class,
            () ->
                authService.signup(
                    new SignupRequestDto("new@test.com", "Passw0rd!", true, false, false)));

    assertEquals(AuthErrorCode.REQUIRED_AGREEMENT_MISSING, exception.getErrorCode());
    verify(userRepository, never()).save(any(User.class));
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

  private static LegalDocument legalDocument(LegalDocumentType type, boolean required) {
    LegalDocument document = instantiate(LegalDocument.class);
    ReflectionTestUtils.setField(document, "documentType", type);
    ReflectionTestUtils.setField(document, "version", "2026-07-v1");
    ReflectionTestUtils.setField(document, "title", type.name());
    ReflectionTestUtils.setField(document, "summary", "summary");
    ReflectionTestUtils.setField(document, "required", required);
    ReflectionTestUtils.setField(document, "active", true);
    ReflectionTestUtils.setField(document, "effectiveAt", OffsetDateTime.now(FIXED_CLOCK));
    return document;
  }

  private static <T> T instantiate(Class<T> type) {
    try {
      Constructor<T> constructor = type.getDeclaredConstructor();
      constructor.setAccessible(true);
      return constructor.newInstance();
    } catch (Exception exception) {
      throw new IllegalStateException("Failed to instantiate " + type.getSimpleName(), exception);
    }
  }
}

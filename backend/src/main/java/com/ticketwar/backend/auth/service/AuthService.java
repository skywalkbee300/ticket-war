package com.ticketwar.backend.auth.service;

import com.ticketwar.backend.account.entity.LegalDocument;
import com.ticketwar.backend.account.entity.LegalDocumentType;
import com.ticketwar.backend.account.entity.UserAgreementConsent;
import com.ticketwar.backend.account.exception.AccountErrorCode;
import com.ticketwar.backend.account.repository.LegalDocumentRepository;
import com.ticketwar.backend.account.repository.UserAgreementConsentRepository;
import com.ticketwar.backend.auth.dto.LoginRequestDto;
import com.ticketwar.backend.auth.dto.LoginResponseDto;
import com.ticketwar.backend.auth.dto.RefreshTokenResponseDto;
import com.ticketwar.backend.auth.dto.SignupRequestDto;
import com.ticketwar.backend.auth.dto.SignupResponseDto;
import com.ticketwar.backend.auth.exception.AuthErrorCode;
import com.ticketwar.backend.global.exception.BusinessException;
import com.ticketwar.backend.global.security.Role;
import com.ticketwar.backend.global.security.jwt.JwtProperties;
import com.ticketwar.backend.global.security.jwt.JwtTokenProvider;
import com.ticketwar.backend.user.entity.User;
import com.ticketwar.backend.user.repository.UserRepository;
import java.time.Clock;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
public class AuthService {

  private final UserRepository userRepository;
  private final PasswordEncoder passwordEncoder;
  private final JwtTokenProvider jwtTokenProvider;
  private final JwtProperties jwtProperties;
  private final RefreshTokenStore refreshTokenStore;
  private final AccessTokenBlacklistStore accessTokenBlacklistStore;
  private final LegalDocumentRepository legalDocumentRepository;
  private final UserAgreementConsentRepository userAgreementConsentRepository;
  private final Clock clock;

  public AuthService(
      UserRepository userRepository,
      PasswordEncoder passwordEncoder,
      JwtTokenProvider jwtTokenProvider,
      JwtProperties jwtProperties,
      RefreshTokenStore refreshTokenStore,
      AccessTokenBlacklistStore accessTokenBlacklistStore,
      LegalDocumentRepository legalDocumentRepository,
      UserAgreementConsentRepository userAgreementConsentRepository,
      Clock clock) {
    this.userRepository = userRepository;
    this.passwordEncoder = passwordEncoder;
    this.jwtTokenProvider = jwtTokenProvider;
    this.jwtProperties = jwtProperties;
    this.refreshTokenStore = refreshTokenStore;
    this.accessTokenBlacklistStore = accessTokenBlacklistStore;
    this.legalDocumentRepository = legalDocumentRepository;
    this.userAgreementConsentRepository = userAgreementConsentRepository;
    this.clock = clock;
  }

  public LoginResult login(LoginRequestDto request) {
    User user =
        userRepository
            .findByEmail(request.email())
            .orElseThrow(() -> new BusinessException(AuthErrorCode.INVALID_CREDENTIALS));
    ensureActive(user);

    if (!passwordEncoder.matches(request.password(), user.getPassword())) {
      throw new BusinessException(AuthErrorCode.INVALID_CREDENTIALS);
    }

    return issueTokens(user);
  }

  public RefreshTokenResult refresh(String refreshToken) {
    if (refreshToken == null || refreshToken.isBlank()) {
      throw new BusinessException(AuthErrorCode.INVALID_REFRESH_TOKEN);
    }

    if (!jwtTokenProvider.validateToken(refreshToken)
        || !jwtTokenProvider.isRefreshToken(refreshToken)) {
      throw new BusinessException(AuthErrorCode.INVALID_REFRESH_TOKEN);
    }

    String oldJti = jwtTokenProvider.getJti(refreshToken);
    if (oldJti == null || oldJti.isBlank()) {
      throw new BusinessException(AuthErrorCode.INVALID_REFRESH_TOKEN);
    }

    Long userId = jwtTokenProvider.getUserId(refreshToken);
    Long storedUserId = refreshTokenStore.findUserIdByJti(oldJti);

    if (storedUserId == null || !storedUserId.equals(userId)) {
      throw new BusinessException(AuthErrorCode.INVALID_REFRESH_TOKEN);
    }

    refreshTokenStore.delete(oldJti);

    User user =
        userRepository
            .findById(userId)
            .orElseThrow(() -> new BusinessException(AuthErrorCode.INVALID_REFRESH_TOKEN));
    ensureActive(user);

    TokenPair tokenPair = createTokenPair(user);
    persistRefreshToken(tokenPair.refreshToken());

    return new RefreshTokenResult(
        new RefreshTokenResponseDto(
            tokenPair.accessToken(), "Bearer", jwtProperties.getAccessTokenExpirationSeconds()),
        tokenPair.refreshToken());
  }

  public void logout(String refreshToken, String accessToken) {
    if (refreshToken == null || refreshToken.isBlank()) {
      // pass
    } else if (jwtTokenProvider.validateToken(refreshToken)
        && jwtTokenProvider.isRefreshToken(refreshToken)) {
      String jti = jwtTokenProvider.getJti(refreshToken);
      if (jti != null && !jti.isBlank()) {
        refreshTokenStore.delete(jti);
      }
    }

    if (accessToken == null || accessToken.isBlank()) {
      return;
    }

    if (!jwtTokenProvider.validateToken(accessToken)
        || !jwtTokenProvider.isAccessToken(accessToken)) {
      return;
    }

    String accessJti = jwtTokenProvider.getJti(accessToken);
    if (accessJti == null || accessJti.isBlank()) {
      return;
    }
    long ttl = jwtTokenProvider.getRemainingValiditySeconds(accessToken);
    accessTokenBlacklistStore.blacklist(accessJti, Duration.ofSeconds(ttl));
  }

  public SignupResponseDto signup(SignupRequestDto request) {
    if (userRepository.existsByEmail(request.email())) {
      throw new BusinessException(AuthErrorCode.DUPLICATE_EMAIL);
    }
    validateRequiredSignupAgreements(request);

    User user = new User(request.email(), passwordEncoder.encode(request.password()), Role.USER);

    User savedUser = userRepository.save(user);
    saveSignupAgreements(savedUser, request);
    return new SignupResponseDto(
        savedUser.getId(), savedUser.getEmail(), savedUser.getRole().name());
  }

  private void validateRequiredSignupAgreements(SignupRequestDto request) {
    if (!request.termsAgreed() || !request.privacyPolicyAgreed()) {
      throw new BusinessException(AuthErrorCode.REQUIRED_AGREEMENT_MISSING);
    }
  }

  private void saveSignupAgreements(User user, SignupRequestDto request) {
    for (LegalDocument document : currentActiveLegalDocuments()) {
      boolean agreed = toSignupAgreementValue(document, request);
      if (document.isRequired() && !agreed) {
        throw new BusinessException(AuthErrorCode.REQUIRED_AGREEMENT_MISSING);
      }
      userAgreementConsentRepository.save(
          new UserAgreementConsent(
              user,
              document.getDocumentType(),
              document.getVersion(),
              agreed,
              "SIGNUP",
              OffsetDateTime.now(clock)));
    }
  }

  private boolean toSignupAgreementValue(LegalDocument document, SignupRequestDto request) {
    if (document.getDocumentType() == LegalDocumentType.TERMS_OF_SERVICE) {
      return request.termsAgreed();
    }
    if (document.getDocumentType() == LegalDocumentType.PRIVACY_POLICY) {
      return request.privacyPolicyAgreed();
    }
    if (document.getDocumentType() == LegalDocumentType.MARKETING_NOTICE) {
      return request.marketingAgreed();
    }
    return document.isRequired();
  }

  private List<LegalDocument> currentActiveLegalDocuments() {
    List<LegalDocument> documents = new ArrayList<>();
    EnumSet<LegalDocumentType> seenTypes = EnumSet.noneOf(LegalDocumentType.class);
    for (LegalDocument document :
        legalDocumentRepository.findByActiveTrueOrderByDocumentTypeAscEffectiveAtDesc()) {
      if (seenTypes.add(document.getDocumentType())) {
        documents.add(document);
      }
    }
    return documents;
  }

  private LoginResult issueTokens(User user) {
    TokenPair tokenPair = createTokenPair(user);
    persistRefreshToken(tokenPair.refreshToken());

    return new LoginResult(
        new LoginResponseDto(
            tokenPair.accessToken(), "Bearer", jwtProperties.getAccessTokenExpirationSeconds()),
        tokenPair.refreshToken());
  }

  private void ensureActive(User user) {
    if (!user.isActive()) {
      throw new BusinessException(AccountErrorCode.ACCOUNT_INACTIVE);
    }
  }

  private TokenPair createTokenPair(User user) {
    String accessToken = jwtTokenProvider.generateAccessToken(user.getId(), user.getRole());
    String refreshToken = jwtTokenProvider.generateRefreshToken(user.getId());
    return new TokenPair(accessToken, refreshToken);
  }

  private void persistRefreshToken(String refreshToken) {
    String jti = jwtTokenProvider.getJti(refreshToken);
    Long userId = jwtTokenProvider.getUserId(refreshToken);
    refreshTokenStore.save(
        jti, userId, Duration.ofSeconds(jwtProperties.getRefreshTokenExpirationSeconds()));
  }

  public record LoginResult(LoginResponseDto response, String refreshToken) {}

  public record RefreshTokenResult(RefreshTokenResponseDto response, String refreshToken) {}

  private record TokenPair(String accessToken, String refreshToken) {}
}

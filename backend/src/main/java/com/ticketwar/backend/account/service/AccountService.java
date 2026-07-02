package com.ticketwar.backend.account.service;

import com.ticketwar.backend.account.dto.AgreementDocumentResponseDto;
import com.ticketwar.backend.account.dto.AgreementStatusResponseDto;
import com.ticketwar.backend.account.dto.ChangePasswordRequestDto;
import com.ticketwar.backend.account.dto.DeactivateAccountRequestDto;
import com.ticketwar.backend.account.dto.MyAccountResponseDto;
import com.ticketwar.backend.account.dto.PasswordResetConfirmRequestDto;
import com.ticketwar.backend.account.dto.PasswordResetRequestDto;
import com.ticketwar.backend.account.dto.PasswordResetRequestResponseDto;
import com.ticketwar.backend.account.dto.UpdateAgreementRequestDto;
import com.ticketwar.backend.account.dto.UpdateMyAccountRequestDto;
import com.ticketwar.backend.account.entity.LegalDocument;
import com.ticketwar.backend.account.entity.UserAgreementConsent;
import com.ticketwar.backend.account.exception.AccountErrorCode;
import com.ticketwar.backend.account.repository.LegalDocumentRepository;
import com.ticketwar.backend.account.repository.UserAgreementConsentRepository;
import com.ticketwar.backend.admin.audit.service.AdminAuditLogService;
import com.ticketwar.backend.auth.service.RefreshTokenStore;
import com.ticketwar.backend.global.exception.BusinessException;
import com.ticketwar.backend.user.entity.User;
import com.ticketwar.backend.user.repository.UserRepository;
import java.time.Clock;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AccountService {
  private static final Duration PASSWORD_RESET_TTL = Duration.ofMinutes(15);

  private final UserRepository userRepository;
  private final PasswordEncoder passwordEncoder;
  private final RefreshTokenStore refreshTokenStore;
  private final PasswordResetTokenStore passwordResetTokenStore;
  private final PasswordResetEmailService passwordResetEmailService;
  private final LegalDocumentRepository legalDocumentRepository;
  private final UserAgreementConsentRepository userAgreementConsentRepository;
  private final AdminAuditLogService adminAuditLogService;
  private final Clock clock;

  public AccountService(
      UserRepository userRepository,
      PasswordEncoder passwordEncoder,
      RefreshTokenStore refreshTokenStore,
      PasswordResetTokenStore passwordResetTokenStore,
      PasswordResetEmailService passwordResetEmailService,
      LegalDocumentRepository legalDocumentRepository,
      UserAgreementConsentRepository userAgreementConsentRepository,
      AdminAuditLogService adminAuditLogService,
      Clock clock) {
    this.userRepository = userRepository;
    this.passwordEncoder = passwordEncoder;
    this.refreshTokenStore = refreshTokenStore;
    this.passwordResetTokenStore = passwordResetTokenStore;
    this.passwordResetEmailService = passwordResetEmailService;
    this.legalDocumentRepository = legalDocumentRepository;
    this.userAgreementConsentRepository = userAgreementConsentRepository;
    this.adminAuditLogService = adminAuditLogService;
    this.clock = clock;
  }

  @Transactional(readOnly = true)
  public MyAccountResponseDto getMyAccount(Long userId) {
    return MyAccountResponseDto.from(findActiveUser(userId));
  }

  @Transactional
  public MyAccountResponseDto updateMyAccount(Long userId, UpdateMyAccountRequestDto request) {
    User user = findActiveUserForUpdate(userId);
    user.updateProfile(request.displayName(), request.phoneNumber());
    recordUserAudit(userId, "ACCOUNT_PROFILE_UPDATED", "displayName,phoneNumber");
    return MyAccountResponseDto.from(user);
  }

  @Transactional
  public void changePassword(Long userId, ChangePasswordRequestDto request) {
    User user = findActiveUserForUpdate(userId);
    if (!passwordEncoder.matches(request.currentPassword(), user.getPassword())) {
      throw new BusinessException(AccountErrorCode.ACCOUNT_PASSWORD_MISMATCH);
    }
    user.changePassword(passwordEncoder.encode(request.newPassword()));
    refreshTokenStore.deleteAllByUserId(userId);
    recordUserAudit(userId, "ACCOUNT_PASSWORD_CHANGED", "password changed and sessions revoked");
  }

  @Transactional
  public PasswordResetRequestResponseDto requestPasswordReset(PasswordResetRequestDto request) {
    String token = null;
    var user = userRepository.findByEmail(request.email()).filter(User::isActive).orElse(null);
    if (user != null) {
      token = UUID.randomUUID().toString();
      passwordResetTokenStore.save(token, user.getEmail(), PASSWORD_RESET_TTL);
      passwordResetEmailService.sendResetToken(
          user.getEmail(), token, PASSWORD_RESET_TTL.toSeconds());
    }
    return new PasswordResetRequestResponseDto(true, PASSWORD_RESET_TTL.toSeconds());
  }

  @Transactional
  public void confirmPasswordReset(PasswordResetConfirmRequestDto request) {
    String email = passwordResetTokenStore.consume(request.resetToken());
    if (email == null) {
      throw new BusinessException(AccountErrorCode.ACCOUNT_NOT_FOUND);
    }
    User user =
        userRepository
            .findByEmail(email)
            .orElseThrow(() -> new BusinessException(AccountErrorCode.ACCOUNT_NOT_FOUND));
    ensureActive(user);
    user.changePassword(passwordEncoder.encode(request.newPassword()));
    refreshTokenStore.deleteAllByUserId(user.getId());
  }

  @Transactional
  public void logoutAllSessions(Long userId) {
    findActiveUser(userId);
    refreshTokenStore.deleteAllByUserId(userId);
    recordUserAudit(userId, "ACCOUNT_SESSIONS_REVOKED", "all refresh sessions revoked");
  }

  @Transactional
  public MyAccountResponseDto deactivate(Long userId, DeactivateAccountRequestDto request) {
    User user = findActiveUserForUpdate(userId);
    OffsetDateTime now = now();
    if (request.maskPersonalData()) {
      String maskedEmail = "deleted+" + user.getId() + "@deleted.ticket-war.local";
      user.maskPersonalData(maskedEmail, passwordEncoder.encode(UUID.randomUUID().toString()), now);
    } else {
      user.deactivate(request.reason(), now);
    }
    refreshTokenStore.deleteAllByUserId(userId);
    recordUserAudit(
        userId,
        request.maskPersonalData() ? "ACCOUNT_DELETED_AND_MASKED" : "ACCOUNT_DEACTIVATED",
        request.reason());
    return MyAccountResponseDto.from(user);
  }

  @Transactional(readOnly = true)
  public AgreementStatusResponseDto getAgreementStatus(Long userId) {
    findActiveUser(userId);
    Map<com.ticketwar.backend.account.entity.LegalDocumentType, UserAgreementConsent>
        latestConsent =
            userAgreementConsentRepository.findLatestByUserId(userId).stream()
                .collect(
                    Collectors.toMap(UserAgreementConsent::getDocumentType, Function.identity()));
    return new AgreementStatusResponseDto(
        currentActiveLegalDocuments().stream()
            .map(
                document -> {
                  UserAgreementConsent consent = latestConsent.get(document.getDocumentType());
                  boolean agreed = consent != null && consent.isAgreed();
                  OffsetDateTime agreedAt = consent == null ? null : consent.getAgreedAt();
                  return AgreementDocumentResponseDto.of(document, agreed, agreedAt);
                })
            .toList());
  }

  @Transactional
  public AgreementStatusResponseDto updateAgreement(
      Long userId, UpdateAgreementRequestDto request) {
    User user = findActiveUserForUpdate(userId);
    LegalDocument document =
        legalDocumentRepository
            .findFirstByDocumentTypeAndActiveTrueOrderByEffectiveAtDesc(request.documentType())
            .orElseThrow(() -> new BusinessException(AccountErrorCode.LEGAL_DOCUMENT_NOT_FOUND));
    if (document.isRequired() && !request.agreed()) {
      throw new BusinessException(AccountErrorCode.REQUIRED_AGREEMENT_CANNOT_BE_DISABLED);
    }
    userAgreementConsentRepository.save(
        new UserAgreementConsent(
            user,
            document.getDocumentType(),
            document.getVersion(),
            request.agreed(),
            "MY_ACCOUNT",
            now()));
    recordUserAudit(
        userId,
        "ACCOUNT_AGREEMENT_CHANGED",
        request.documentType().name() + "=" + request.agreed());
    return getAgreementStatus(userId);
  }

  private List<LegalDocument> currentActiveLegalDocuments() {
    List<LegalDocument> documents = new ArrayList<>();
    EnumSet<com.ticketwar.backend.account.entity.LegalDocumentType> seenTypes =
        EnumSet.noneOf(com.ticketwar.backend.account.entity.LegalDocumentType.class);
    for (LegalDocument document :
        legalDocumentRepository.findByActiveTrueOrderByDocumentTypeAscEffectiveAtDesc()) {
      if (seenTypes.add(document.getDocumentType())) {
        documents.add(document);
      }
    }
    return documents;
  }

  private void recordUserAudit(Long userId, String action, String reason) {
    adminAuditLogService.record(
        userId, "USER", action, "USER", String.valueOf(userId), reason, null, "ACCOUNT", "SELF");
  }

  private OffsetDateTime now() {
    return OffsetDateTime.now(clock);
  }

  private User findActiveUser(Long userId) {
    User user =
        userRepository
            .findById(userId)
            .orElseThrow(() -> new BusinessException(AccountErrorCode.ACCOUNT_NOT_FOUND));
    ensureActive(user);
    return user;
  }

  private User findActiveUserForUpdate(Long userId) {
    User user =
        userRepository
            .findByIdForUpdate(userId)
            .orElseThrow(() -> new BusinessException(AccountErrorCode.ACCOUNT_NOT_FOUND));
    ensureActive(user);
    return user;
  }

  private static void ensureActive(User user) {
    if (!user.isActive()) {
      throw new BusinessException(AccountErrorCode.ACCOUNT_INACTIVE);
    }
  }
}

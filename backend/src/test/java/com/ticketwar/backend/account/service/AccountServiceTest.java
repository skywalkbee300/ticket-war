package com.ticketwar.backend.account.service;

import static com.ticketwar.backend.support.DomainFixtures.user;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ticketwar.backend.account.dto.ChangePasswordRequestDto;
import com.ticketwar.backend.account.dto.DeactivateAccountRequestDto;
import com.ticketwar.backend.account.dto.PasswordResetConfirmRequestDto;
import com.ticketwar.backend.account.dto.PasswordResetRequestDto;
import com.ticketwar.backend.account.dto.UpdateAgreementRequestDto;
import com.ticketwar.backend.account.dto.UpdateMyAccountRequestDto;
import com.ticketwar.backend.account.entity.LegalDocument;
import com.ticketwar.backend.account.entity.LegalDocumentType;
import com.ticketwar.backend.account.entity.UserAgreementConsent;
import com.ticketwar.backend.account.exception.AccountErrorCode;
import com.ticketwar.backend.account.repository.LegalDocumentRepository;
import com.ticketwar.backend.account.repository.UserAgreementConsentRepository;
import com.ticketwar.backend.admin.audit.service.AdminAuditLogService;
import com.ticketwar.backend.auth.service.RefreshTokenStore;
import com.ticketwar.backend.global.exception.BusinessException;
import com.ticketwar.backend.global.security.Role;
import com.ticketwar.backend.user.entity.User;
import com.ticketwar.backend.user.entity.UserStatus;
import com.ticketwar.backend.user.repository.UserRepository;
import java.lang.reflect.Constructor;
import java.time.Clock;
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
class AccountServiceTest {

  private static final Clock FIXED_CLOCK =
      Clock.fixed(Instant.parse("2026-07-01T00:00:00Z"), ZoneOffset.UTC);
  private static final OffsetDateTime NOW = OffsetDateTime.now(FIXED_CLOCK);

  @Mock private UserRepository userRepository;
  @Mock private PasswordEncoder passwordEncoder;
  @Mock private RefreshTokenStore refreshTokenStore;
  @Mock private PasswordResetTokenStore passwordResetTokenStore;
  @Mock private PasswordResetEmailService passwordResetEmailService;
  @Mock private LegalDocumentRepository legalDocumentRepository;
  @Mock private UserAgreementConsentRepository userAgreementConsentRepository;
  @Mock private AdminAuditLogService adminAuditLogService;

  private AccountService accountService;

  @BeforeEach
  void setUp() {
    accountService =
        new AccountService(
            userRepository,
            passwordEncoder,
            refreshTokenStore,
            passwordResetTokenStore,
            passwordResetEmailService,
            legalDocumentRepository,
            userAgreementConsentRepository,
            adminAuditLogService,
            FIXED_CLOCK);
  }

  @Test
  void updateMyAccount_shouldNormalizeProfileFields() {
    User existingUser = user(1L, "fan@example.com", "encoded", Role.USER);
    when(userRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(existingUser));

    var response =
        accountService.updateMyAccount(
            1L, new UpdateMyAccountRequestDto("  잠실 팬  ", " 010-1234-5678 "));

    assertEquals("잠실 팬", response.displayName());
    assertEquals("010-1234-5678", response.phoneNumber());
    verify(adminAuditLogService)
        .record(
            eq(1L),
            eq("USER"),
            eq("ACCOUNT_PROFILE_UPDATED"),
            eq("USER"),
            eq("1"),
            eq("displayName,phoneNumber"),
            eq(null),
            eq("ACCOUNT"),
            eq("SELF"));
  }

  @Test
  void changePassword_shouldThrow_whenCurrentPasswordMismatches() {
    User existingUser = user(1L, "fan@example.com", "encoded", Role.USER);
    when(userRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(existingUser));
    when(passwordEncoder.matches("wrong", "encoded")).thenReturn(false);

    BusinessException exception =
        assertThrows(
            BusinessException.class,
            () ->
                accountService.changePassword(
                    1L, new ChangePasswordRequestDto("wrong", "NewPassw0rd!")));

    assertEquals(AccountErrorCode.ACCOUNT_PASSWORD_MISMATCH, exception.getErrorCode());
  }

  @Test
  void changePassword_shouldUpdatePassword_andLogoutAllSessions() {
    User existingUser = user(1L, "fan@example.com", "encoded", Role.USER);
    when(userRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(existingUser));
    when(passwordEncoder.matches("Passw0rd!", "encoded")).thenReturn(true);
    when(passwordEncoder.encode("NewPassw0rd!")).thenReturn("new-encoded");

    accountService.changePassword(1L, new ChangePasswordRequestDto("Passw0rd!", "NewPassw0rd!"));

    assertEquals("new-encoded", existingUser.getPassword());
    verify(refreshTokenStore).deleteAllByUserId(1L);
    verify(adminAuditLogService)
        .record(
            eq(1L),
            eq("USER"),
            eq("ACCOUNT_PASSWORD_CHANGED"),
            eq("USER"),
            eq("1"),
            eq("password changed and sessions revoked"),
            eq(null),
            eq("ACCOUNT"),
            eq("SELF"));
  }

  @Test
  void requestAndConfirmPasswordReset_shouldConsumeTokenAndRotatePassword() {
    User existingUser = user(1L, "fan@example.com", "encoded", Role.USER);
    when(userRepository.findByEmail("fan@example.com")).thenReturn(Optional.of(existingUser));
    when(passwordResetTokenStore.consume("reset-token")).thenReturn("fan@example.com");
    when(passwordEncoder.encode("NewPassw0rd!")).thenReturn("new-encoded");

    var response =
        accountService.requestPasswordReset(new PasswordResetRequestDto("fan@example.com"));
    assertEquals(true, response.accepted());
    assertEquals(900L, response.expiresInSeconds());
    verify(passwordResetEmailService).sendResetToken(eq("fan@example.com"), any(), eq(900L));

    accountService.confirmPasswordReset(
        new PasswordResetConfirmRequestDto("reset-token", "NewPassw0rd!"));

    assertEquals("new-encoded", existingUser.getPassword());
    verify(passwordResetTokenStore).save(any(), eq("fan@example.com"), any());
    verify(refreshTokenStore).deleteAllByUserId(1L);
  }

  @Test
  void updateAgreement_shouldRejectDisablingRequiredDocument() {
    User existingUser = user(1L, "fan@example.com", "encoded", Role.USER);
    LegalDocument document = legalDocument(LegalDocumentType.TERMS_OF_SERVICE, true);
    when(userRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(existingUser));
    when(legalDocumentRepository.findFirstByDocumentTypeAndActiveTrueOrderByEffectiveAtDesc(
            LegalDocumentType.TERMS_OF_SERVICE))
        .thenReturn(Optional.of(document));

    BusinessException exception =
        assertThrows(
            BusinessException.class,
            () ->
                accountService.updateAgreement(
                    1L, new UpdateAgreementRequestDto(LegalDocumentType.TERMS_OF_SERVICE, false)));

    assertEquals(AccountErrorCode.REQUIRED_AGREEMENT_CANNOT_BE_DISABLED, exception.getErrorCode());
  }

  @Test
  void updateAgreement_shouldSaveOptionalConsent() {
    User existingUser = user(1L, "fan@example.com", "encoded", Role.USER);
    LegalDocument document = legalDocument(LegalDocumentType.MARKETING_NOTICE, false);
    when(userRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(existingUser));
    when(userRepository.findById(1L)).thenReturn(Optional.of(existingUser));
    when(legalDocumentRepository.findFirstByDocumentTypeAndActiveTrueOrderByEffectiveAtDesc(
            LegalDocumentType.MARKETING_NOTICE))
        .thenReturn(Optional.of(document));
    when(userAgreementConsentRepository.findLatestByUserId(1L)).thenReturn(List.of());
    when(legalDocumentRepository.findByActiveTrueOrderByDocumentTypeAscEffectiveAtDesc())
        .thenReturn(List.of(document));

    accountService.updateAgreement(
        1L, new UpdateAgreementRequestDto(LegalDocumentType.MARKETING_NOTICE, true));

    ArgumentCaptor<UserAgreementConsent> captor =
        ArgumentCaptor.forClass(UserAgreementConsent.class);
    verify(userAgreementConsentRepository).save(captor.capture());
    assertEquals(LegalDocumentType.MARKETING_NOTICE, captor.getValue().getDocumentType());
    assertEquals(true, captor.getValue().isAgreed());
  }

  @Test
  void getAgreementStatus_shouldReturnLatestActiveDocumentPerTypeOnly() {
    User existingUser = user(1L, "fan@example.com", "encoded", Role.USER);
    LegalDocument latestTerms = legalDocument(LegalDocumentType.TERMS_OF_SERVICE, true);
    LegalDocument olderTerms = legalDocument(LegalDocumentType.TERMS_OF_SERVICE, true);
    when(userRepository.findById(1L)).thenReturn(Optional.of(existingUser));
    when(userAgreementConsentRepository.findLatestByUserId(1L)).thenReturn(List.of());
    when(legalDocumentRepository.findByActiveTrueOrderByDocumentTypeAscEffectiveAtDesc())
        .thenReturn(List.of(latestTerms, olderTerms));

    var response = accountService.getAgreementStatus(1L);

    assertEquals(1, response.agreements().size());
    assertEquals(
        LegalDocumentType.TERMS_OF_SERVICE, response.agreements().getFirst().documentType());
  }

  @Test
  void deactivate_shouldMaskPersonalData_whenRequested() {
    User existingUser = user(1L, "fan@example.com", "encoded", Role.USER);
    existingUser.updateProfile("팬", "010-1234-5678");
    when(userRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(existingUser));
    when(passwordEncoder.encode(any())).thenReturn("masked-password");

    var response = accountService.deactivate(1L, new DeactivateAccountRequestDto("탈퇴 요청", true));

    assertEquals(UserStatus.DELETED, response.status());
    assertEquals("deleted+1@deleted.ticket-war.local", response.email());
    assertEquals(null, response.displayName());
    verify(refreshTokenStore).deleteAllByUserId(1L);
  }

  private static LegalDocument legalDocument(LegalDocumentType type, boolean required) {
    LegalDocument document = instantiate(LegalDocument.class);
    ReflectionTestUtils.setField(document, "documentType", type);
    ReflectionTestUtils.setField(document, "version", "2026-07-v1");
    ReflectionTestUtils.setField(document, "title", type.name());
    ReflectionTestUtils.setField(document, "summary", "summary");
    ReflectionTestUtils.setField(document, "required", required);
    ReflectionTestUtils.setField(document, "active", true);
    ReflectionTestUtils.setField(document, "effectiveAt", NOW);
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

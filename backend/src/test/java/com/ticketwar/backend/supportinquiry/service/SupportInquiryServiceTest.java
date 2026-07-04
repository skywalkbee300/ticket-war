package com.ticketwar.backend.supportinquiry.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ticketwar.backend.admin.audit.service.AdminAuditLogService;
import com.ticketwar.backend.global.exception.BusinessException;
import com.ticketwar.backend.global.exception.CommonErrorCode;
import com.ticketwar.backend.global.security.AdminAuthorizationService;
import com.ticketwar.backend.integration.notification.NotificationRequestPort;
import com.ticketwar.backend.supportinquiry.dto.SupportInquiryAnswerRequestDto;
import com.ticketwar.backend.supportinquiry.dto.SupportInquiryCreateRequestDto;
import com.ticketwar.backend.supportinquiry.dto.SupportInquiryStatusUpdateRequestDto;
import com.ticketwar.backend.supportinquiry.entity.SupportInquiry;
import com.ticketwar.backend.supportinquiry.entity.SupportInquiryType;
import com.ticketwar.backend.supportinquiry.repository.SupportInquiryRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class SupportInquiryServiceTest {

  @Mock private SupportInquiryRepository supportInquiryRepository;
  @Mock private NotificationRequestPort notificationRequestPort;
  @Mock private AdminAuditLogService adminAuditLogService;
  @Mock private AdminAuthorizationService adminAuthorizationService;

  private SupportInquiryService service;

  @BeforeEach
  void setUp() {
    service =
        new SupportInquiryService(
            supportInquiryRepository,
            notificationRequestPort,
            adminAuditLogService,
            adminAuthorizationService,
            Clock.fixed(Instant.parse("2026-07-01T00:00:00Z"), ZoneOffset.UTC));
  }

  @Test
  void create_shouldSaveInquiryWithTrimmedValues() {
    when(supportInquiryRepository.save(any(SupportInquiry.class)))
        .thenAnswer(invocation -> invocation.getArgument(0));

    var response =
        service.create(
            10L,
            new SupportInquiryCreateRequestDto(
                "payment", " 결제 문의 ", " 결제는 됐는데 티켓이 없어요. ", " pay_1 ", null));

    assertEquals("PAYMENT", response.type());
    assertEquals("결제 문의", response.subject());
    assertEquals("pay_1", response.bookingReference());
    assertEquals("RECEIVED", response.status());
  }

  @Test
  void create_shouldThrowWhenTypeInvalid() {
    BusinessException exception =
        assertThrows(
            BusinessException.class,
            () ->
                service.create(
                    10L, new SupportInquiryCreateRequestDto("unknown", "문의", "내용", null, null)));

    assertEquals(CommonErrorCode.INVALID_REQUEST, exception.getErrorCode());
  }

  @Test
  void answer_shouldNotifyUserAndRecordAuditLog() {
    SupportInquiry inquiry = inquiry();
    when(supportInquiryRepository.findById(1L)).thenReturn(Optional.of(inquiry));
    var authentication = new TestingAuthenticationToken("admin", "pw", "ROLE_OPS_ADMIN");
    when(adminAuthorizationService.resolveActorRole(any(), any(), any())).thenReturn("OPS_ADMIN");

    var response =
        service.answer(
            99L, authentication, 1L, new SupportInquiryAnswerRequestDto("티켓 목록을 다시 확인해 주세요."));

    assertEquals("ANSWERED", response.status());
    assertEquals("티켓 목록을 다시 확인해 주세요.", response.adminResponse());
    verify(notificationRequestPort).notifyInquiryAnswered(10L, 1L, "결제 문의");
    verify(adminAuditLogService)
        .record(
            99L,
            "OPS_ADMIN",
            "SUPPORT_INQUIRY_ANSWERED",
            "SUPPORT_INQUIRY",
            "1",
            "문의 답변 등록",
            null,
            "USER",
            "10");
  }

  @Test
  void updateStatus_shouldCloseInquiryAndRecordAuditLog() {
    SupportInquiry inquiry = inquiry();
    when(supportInquiryRepository.findById(1L)).thenReturn(Optional.of(inquiry));
    var authentication = new TestingAuthenticationToken("admin", "pw", "ROLE_OPS_ADMIN");
    when(adminAuthorizationService.resolveActorRole(any(), any(), any())).thenReturn("OPS_ADMIN");

    var response =
        service.updateStatus(
            99L, authentication, 1L, new SupportInquiryStatusUpdateRequestDto("closed", "처리 완료"));

    assertEquals("CLOSED", response.status());
    verify(adminAuditLogService)
        .record(
            99L,
            "OPS_ADMIN",
            "SUPPORT_INQUIRY_STATUS_CHANGED",
            "SUPPORT_INQUIRY",
            "1",
            "처리 완료",
            null,
            "USER",
            "10");
  }

  @Test
  void getMyInquiry_shouldThrowWhenMissing() {
    when(supportInquiryRepository.findByIdAndUserId(1L, 10L)).thenReturn(Optional.empty());

    BusinessException exception =
        assertThrows(BusinessException.class, () -> service.getMyInquiry(10L, 1L));

    assertEquals(CommonErrorCode.NOT_FOUND, exception.getErrorCode());
  }

  private SupportInquiry inquiry() {
    SupportInquiry inquiry =
        new SupportInquiry(
            10L,
            SupportInquiryType.PAYMENT,
            "결제 문의",
            "결제는 됐는데 티켓이 없어요.",
            "pay_1",
            null,
            OffsetDateTime.parse("2026-07-01T00:00:00Z"));
    ReflectionTestUtils.setField(inquiry, "id", 1L);
    return inquiry;
  }
}

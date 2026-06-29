package com.ticketwar.backend.payment.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ticketwar.backend.global.exception.BusinessException;
import com.ticketwar.backend.global.exception.CommonErrorCode;
import com.ticketwar.backend.global.security.AdminAuthorizationService;
import com.ticketwar.backend.payment.dto.AdminPaymentBatchCancelRequestDto;
import com.ticketwar.backend.payment.dto.AdminPaymentCancelRequestDto;
import com.ticketwar.backend.payment.dto.PaymentBatchResultResponseDto;
import com.ticketwar.backend.payment.dto.PaymentResultResponseDto;
import com.ticketwar.backend.payment.service.PaymentService;
import java.time.OffsetDateTime;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

@ExtendWith(MockitoExtension.class)
class PaymentAdminControllerTest {

  @Mock private PaymentService paymentService;

  private PaymentAdminController controller;

  @BeforeEach
  void setUp() {
    controller = new PaymentAdminController(paymentService, new AdminAuthorizationService());
  }

  @Test
  void cancelByAdmin_shouldReturnOk_whenAdminAuthorityPresent() {
    Long adminId = 1L;
    Authentication authentication =
        new UsernamePasswordAuthenticationToken(
            adminId, null, List.of(new SimpleGrantedAuthority("ROLE_OPS_ADMIN")));
    PaymentResultResponseDto responseDto =
        new PaymentResultResponseDto(
            "pay_admin_1",
            "CANCELLED",
            "CANCELLED",
            "AVAILABLE",
            OffsetDateTime.parse("2026-04-05T22:00:00+09:00"));
    when(paymentService.cancelByAdmin(adminId, "OPS_ADMIN", "pay_admin_1", "웹훅 실패 보상"))
        .thenReturn(responseDto);

    ResponseEntity<PaymentResultResponseDto> response =
        controller.cancelByAdmin(
            adminId, authentication, "pay_admin_1", new AdminPaymentCancelRequestDto("웹훅 실패 보상"));

    assertEquals(200, response.getStatusCode().value());
    assertEquals("CANCELLED", response.getBody().paymentStatus());
    verify(paymentService).cancelByAdmin(adminId, "OPS_ADMIN", "pay_admin_1", "웹훅 실패 보상");
  }

  @Test
  void cancelBatchByAdmin_shouldReturnOk_whenAdminAuthorityPresent() {
    Long adminId = 1L;
    Authentication authentication =
        new UsernamePasswordAuthenticationToken(
            adminId, null, List.of(new SimpleGrantedAuthority("ROLE_OPS_ADMIN")));
    AdminPaymentBatchCancelRequestDto request =
        new AdminPaymentBatchCancelRequestDto(List.of("pay_admin_1", "pay_admin_2"), "배치 수동 환불 보상");
    PaymentBatchResultResponseDto responseDto =
        new PaymentBatchResultResponseDto(
            List.of(
                new PaymentResultResponseDto(
                    "pay_admin_1",
                    "CANCELLED",
                    "CANCELLED",
                    "AVAILABLE",
                    OffsetDateTime.parse("2026-04-05T22:00:00+09:00")),
                new PaymentResultResponseDto(
                    "pay_admin_2",
                    "CANCELLED",
                    "CANCELLED",
                    "AVAILABLE",
                    OffsetDateTime.parse("2026-04-05T22:00:01+09:00"))));
    when(paymentService.cancelBatchByAdmin(
            adminId, "OPS_ADMIN", request.paymentRequestIds(), request.reason()))
        .thenReturn(responseDto);

    ResponseEntity<PaymentBatchResultResponseDto> response =
        controller.cancelBatchByAdmin(adminId, authentication, request);

    assertEquals(200, response.getStatusCode().value());
    assertEquals(2, response.getBody().payments().size());
    verify(paymentService)
        .cancelBatchByAdmin(adminId, "OPS_ADMIN", request.paymentRequestIds(), request.reason());
  }

  @Test
  void cancelByAdmin_shouldThrowForbidden_whenAdminAuthorityMissing() {
    Long userId = 2L;
    Authentication authentication =
        new UsernamePasswordAuthenticationToken(
            userId, null, List.of(new SimpleGrantedAuthority("ROLE_USER")));

    BusinessException exception =
        assertThrows(
            BusinessException.class,
            () ->
                controller.cancelByAdmin(
                    userId,
                    authentication,
                    "pay_no_admin",
                    new AdminPaymentCancelRequestDto("권한 없음")));

    assertEquals(CommonErrorCode.FORBIDDEN, exception.getErrorCode());
    verify(paymentService, never()).cancelByAdmin(userId, "pay_no_admin", "권한 없음");
  }
}

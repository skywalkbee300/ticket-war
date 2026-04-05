package com.ticketwar.backend.payment.controller;

import com.ticketwar.backend.global.exception.BusinessException;
import com.ticketwar.backend.global.exception.CommonErrorCode;
import com.ticketwar.backend.payment.docs.PaymentAdminApiDocs;
import com.ticketwar.backend.payment.dto.AdminPaymentBatchCancelRequestDto;
import com.ticketwar.backend.payment.dto.AdminPaymentCancelRequestDto;
import com.ticketwar.backend.payment.dto.PaymentBatchResultResponseDto;
import com.ticketwar.backend.payment.dto.PaymentResultResponseDto;
import com.ticketwar.backend.payment.service.PaymentService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin/payments")
public class PaymentAdminController implements PaymentAdminApiDocs {

  private static final String ADMIN_AUTHORITY = "ROLE_ADMIN";

  private final PaymentService paymentService;

  public PaymentAdminController(PaymentService paymentService) {
    this.paymentService = paymentService;
  }

  @PostMapping("/{paymentRequestId}/cancel")
  @Override
  public ResponseEntity<PaymentResultResponseDto> cancelByAdmin(
      @AuthenticationPrincipal Long adminId,
      Authentication authentication,
      @PathVariable String paymentRequestId,
      @Valid @RequestBody AdminPaymentCancelRequestDto request) {
    ensureAdminAuthority(authentication);
    return ResponseEntity.ok(
        paymentService.cancelByAdmin(adminId, paymentRequestId, request.reason()));
  }

  @PostMapping("/cancel/batch")
  @Override
  public ResponseEntity<PaymentBatchResultResponseDto> cancelBatchByAdmin(
      @AuthenticationPrincipal Long adminId,
      Authentication authentication,
      @Valid @RequestBody AdminPaymentBatchCancelRequestDto request) {
    ensureAdminAuthority(authentication);
    return ResponseEntity.ok(
        paymentService.cancelBatchByAdmin(adminId, request.paymentRequestIds(), request.reason()));
  }

  private void ensureAdminAuthority(Authentication authentication) {
    if (authentication == null
        || authentication.getAuthorities() == null
        || authentication.getAuthorities().stream()
            .noneMatch(authority -> ADMIN_AUTHORITY.equals(authority.getAuthority()))) {
      throw new BusinessException(CommonErrorCode.FORBIDDEN);
    }
  }
}

package com.ticketwar.backend.payment.controller;

import com.ticketwar.backend.global.security.AdminAuthorizationService;
import com.ticketwar.backend.global.security.Role;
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

  private final PaymentService paymentService;
  private final AdminAuthorizationService adminAuthorizationService;

  public PaymentAdminController(
      PaymentService paymentService, AdminAuthorizationService adminAuthorizationService) {
    this.paymentService = paymentService;
    this.adminAuthorizationService = adminAuthorizationService;
  }

  @PostMapping("/{paymentRequestId}/cancel")
  @Override
  public ResponseEntity<PaymentResultResponseDto> cancelByAdmin(
      @AuthenticationPrincipal Long adminId,
      Authentication authentication,
      @PathVariable String paymentRequestId,
      @Valid @RequestBody AdminPaymentCancelRequestDto request) {
    adminAuthorizationService.requireAny(authentication, Role.PAYMENT_ADMIN, Role.OPS_ADMIN);
    String actorRole =
        adminAuthorizationService.resolveActorRole(
            authentication, Role.PAYMENT_ADMIN, Role.OPS_ADMIN);
    return ResponseEntity.ok(
        paymentService.cancelByAdmin(adminId, actorRole, paymentRequestId, request.reason()));
  }

  @PostMapping("/cancel/batch")
  @Override
  public ResponseEntity<PaymentBatchResultResponseDto> cancelBatchByAdmin(
      @AuthenticationPrincipal Long adminId,
      Authentication authentication,
      @Valid @RequestBody AdminPaymentBatchCancelRequestDto request) {
    adminAuthorizationService.requireAny(authentication, Role.PAYMENT_ADMIN, Role.OPS_ADMIN);
    String actorRole =
        adminAuthorizationService.resolveActorRole(
            authentication, Role.PAYMENT_ADMIN, Role.OPS_ADMIN);
    return ResponseEntity.ok(
        paymentService.cancelBatchByAdmin(
            adminId, actorRole, request.paymentRequestIds(), request.reason()));
  }
}

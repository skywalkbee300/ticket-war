package com.ticketwar.backend.payment.controller;

import com.ticketwar.backend.payment.docs.PaymentApiDocs;
import com.ticketwar.backend.payment.dto.PaymentBatchActionRequestDto;
import com.ticketwar.backend.payment.dto.PaymentBatchEntryRequestDto;
import com.ticketwar.backend.payment.dto.PaymentBatchEntryResponseDto;
import com.ticketwar.backend.payment.dto.PaymentBatchResultResponseDto;
import com.ticketwar.backend.payment.dto.PaymentCheckoutCompleteRequestDto;
import com.ticketwar.backend.payment.dto.PaymentCheckoutCompleteResponseDto;
import com.ticketwar.backend.payment.dto.PaymentCheckoutPrepareRequestDto;
import com.ticketwar.backend.payment.dto.PaymentCheckoutPrepareResponseDto;
import com.ticketwar.backend.payment.dto.PaymentEntryRequestDto;
import com.ticketwar.backend.payment.dto.PaymentEntryResponseDto;
import com.ticketwar.backend.payment.dto.PaymentFailRequestDto;
import com.ticketwar.backend.payment.dto.PaymentReceiptResponseDto;
import com.ticketwar.backend.payment.dto.PaymentResultResponseDto;
import com.ticketwar.backend.payment.dto.PaymentWebhookResponseDto;
import com.ticketwar.backend.payment.dto.RefundablePaymentListResponseDto;
import com.ticketwar.backend.payment.service.PaymentCheckoutService;
import com.ticketwar.backend.payment.service.PaymentClientResultGuard;
import com.ticketwar.backend.payment.service.PaymentService;
import com.ticketwar.backend.payment.service.PaymentWebhookService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/payments")
public class PaymentController implements PaymentApiDocs {

  private final PaymentService paymentService;
  private final PaymentCheckoutService paymentCheckoutService;
  private final PaymentWebhookService paymentWebhookService;
  private final PaymentClientResultGuard clientResultGuard;

  public PaymentController(
      PaymentService paymentService,
      PaymentCheckoutService paymentCheckoutService,
      PaymentWebhookService paymentWebhookService,
      PaymentClientResultGuard clientResultGuard) {
    this.paymentService = paymentService;
    this.paymentCheckoutService = paymentCheckoutService;
    this.paymentWebhookService = paymentWebhookService;
    this.clientResultGuard = clientResultGuard;
  }

  @PostMapping("/entry")
  @Override
  public ResponseEntity<PaymentEntryResponseDto> entry(
      @AuthenticationPrincipal Long userId, @Valid @RequestBody PaymentEntryRequestDto request) {
    return ResponseEntity.ok(paymentService.entry(userId, request));
  }

  @PostMapping("/entry/batch")
  @Override
  public ResponseEntity<PaymentBatchEntryResponseDto> entryBatch(
      @AuthenticationPrincipal Long userId,
      @Valid @RequestBody PaymentBatchEntryRequestDto request) {
    return ResponseEntity.ok(paymentService.entryBatch(userId, request));
  }

  @PostMapping("/checkout/prepare")
  public ResponseEntity<PaymentCheckoutPrepareResponseDto> prepareCheckout(
      @AuthenticationPrincipal Long userId,
      @Valid @RequestBody PaymentCheckoutPrepareRequestDto request) {
    return ResponseEntity.ok(paymentCheckoutService.prepare(userId, request));
  }

  @PostMapping("/checkout/complete")
  public ResponseEntity<PaymentCheckoutCompleteResponseDto> completeCheckout(
      @AuthenticationPrincipal Long userId,
      @Valid @RequestBody PaymentCheckoutCompleteRequestDto request) {
    return ResponseEntity.ok(paymentCheckoutService.complete(userId, request));
  }

  @GetMapping("/refundable")
  @Override
  public ResponseEntity<RefundablePaymentListResponseDto> refundablePayments(
      @AuthenticationPrincipal Long userId, @RequestParam(required = false) Long gameId) {
    return ResponseEntity.status(HttpStatus.OK)
        .body(paymentService.getRefundablePayments(userId, gameId));
  }

  @GetMapping("/{paymentRequestId}/receipt")
  public ResponseEntity<PaymentReceiptResponseDto> receipt(
      @AuthenticationPrincipal Long userId, @PathVariable String paymentRequestId) {
    return ResponseEntity.ok(paymentService.getReceipt(userId, paymentRequestId));
  }

  @PostMapping("/{paymentRequestId}/success")
  @Override
  public ResponseEntity<PaymentResultResponseDto> success(
      @AuthenticationPrincipal Long userId, @PathVariable String paymentRequestId) {
    clientResultGuard.requireSandboxProvider();
    return ResponseEntity.ok(paymentService.success(userId, paymentRequestId));
  }

  @PostMapping("/success/batch")
  @Override
  public ResponseEntity<PaymentBatchResultResponseDto> successBatch(
      @AuthenticationPrincipal Long userId,
      @Valid @RequestBody PaymentBatchActionRequestDto request) {
    clientResultGuard.requireSandboxProvider();
    return ResponseEntity.ok(paymentService.successBatch(userId, request.paymentRequestIds()));
  }

  @PostMapping("/{paymentRequestId}/fail")
  @Override
  public ResponseEntity<PaymentResultResponseDto> fail(
      @AuthenticationPrincipal Long userId,
      @PathVariable String paymentRequestId,
      @RequestBody(required = false) PaymentFailRequestDto request) {
    clientResultGuard.requireSandboxProvider();
    String reason = request == null ? null : request.reason();
    return ResponseEntity.ok(paymentService.fail(userId, paymentRequestId, reason));
  }

  @PostMapping("/fail/batch")
  @Override
  public ResponseEntity<PaymentBatchResultResponseDto> failBatch(
      @AuthenticationPrincipal Long userId,
      @Valid @RequestBody PaymentBatchActionRequestDto request) {
    clientResultGuard.requireSandboxProvider();
    return ResponseEntity.ok(
        paymentService.failBatch(userId, request.paymentRequestIds(), request.reason()));
  }

  @PostMapping("/{paymentRequestId}/cancel")
  @Override
  public ResponseEntity<PaymentResultResponseDto> cancel(
      @AuthenticationPrincipal Long userId,
      @PathVariable String paymentRequestId,
      @RequestBody(required = false) PaymentFailRequestDto request) {
    clientResultGuard.requireSandboxProvider();
    String reason = request == null ? null : request.reason();
    return ResponseEntity.ok(paymentService.cancel(userId, paymentRequestId, reason));
  }

  @PostMapping("/cancel/batch")
  @Override
  public ResponseEntity<PaymentBatchResultResponseDto> cancelBatch(
      @AuthenticationPrincipal Long userId,
      @Valid @RequestBody PaymentBatchActionRequestDto request) {
    clientResultGuard.requireSandboxProvider();
    return ResponseEntity.ok(
        paymentService.cancelBatch(userId, request.paymentRequestIds(), request.reason()));
  }

  @PostMapping("/webhook")
  @Override
  public ResponseEntity<PaymentWebhookResponseDto> webhook(
      HttpServletRequest request, @RequestBody String rawBody) {
    return ResponseEntity.ok(paymentWebhookService.handle(request, rawBody));
  }
}

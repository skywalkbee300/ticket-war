package com.ticketwar.paymentservice.payment.controller;

import com.ticketwar.paymentservice.payment.dto.PaymentOperationRequestDto;
import com.ticketwar.paymentservice.payment.dto.PaymentOperationResponseDto;
import com.ticketwar.paymentservice.payment.dto.PaymentSnapshotResponseDto;
import com.ticketwar.paymentservice.payment.dto.PaymentSnapshotUpsertRequestDto;
import com.ticketwar.paymentservice.payment.dto.PaymentWebhookRequestDto;
import com.ticketwar.paymentservice.payment.dto.PaymentWebhookResponseDto;
import com.ticketwar.paymentservice.payment.service.PaymentOperationService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/internal/payments")
public class InternalPaymentController {

  private final PaymentOperationService paymentOperationService;

  public InternalPaymentController(PaymentOperationService paymentOperationService) {
    this.paymentOperationService = paymentOperationService;
  }

  @GetMapping("/{paymentRequestId}")
  public ResponseEntity<PaymentSnapshotResponseDto> getPayment(
      @PathVariable String paymentRequestId) {
    return ResponseEntity.ok(paymentOperationService.getPayment(paymentRequestId));
  }

  @PostMapping("/snapshots")
  public ResponseEntity<PaymentSnapshotResponseDto> syncSnapshot(
      @Valid @RequestBody PaymentSnapshotUpsertRequestDto request) {
    return ResponseEntity.ok(paymentOperationService.syncSnapshot(request));
  }

  @PostMapping("/{paymentRequestId}/succeed")
  public ResponseEntity<PaymentOperationResponseDto> succeed(
      @PathVariable String paymentRequestId,
      @RequestHeader(name = "X-Trace-Id", required = false) String traceId,
      @Valid @RequestBody(required = false) PaymentOperationRequestDto request) {
    return ResponseEntity.ok(paymentOperationService.succeed(paymentRequestId, request, traceId));
  }

  @PostMapping("/{paymentRequestId}/fail")
  public ResponseEntity<PaymentOperationResponseDto> fail(
      @PathVariable String paymentRequestId,
      @RequestHeader(name = "X-Trace-Id", required = false) String traceId,
      @Valid @RequestBody(required = false) PaymentOperationRequestDto request) {
    return ResponseEntity.ok(paymentOperationService.fail(paymentRequestId, request, traceId));
  }

  @PostMapping("/{paymentRequestId}/cancel")
  public ResponseEntity<PaymentOperationResponseDto> cancel(
      @PathVariable String paymentRequestId,
      @RequestHeader(name = "X-Trace-Id", required = false) String traceId,
      @Valid @RequestBody(required = false) PaymentOperationRequestDto request) {
    return ResponseEntity.ok(paymentOperationService.cancel(paymentRequestId, request, traceId));
  }

  @PostMapping("/{paymentRequestId}/refund")
  public ResponseEntity<PaymentOperationResponseDto> refund(
      @PathVariable String paymentRequestId,
      @RequestHeader(name = "X-Trace-Id", required = false) String traceId,
      @Valid @RequestBody(required = false) PaymentOperationRequestDto request) {
    return ResponseEntity.ok(paymentOperationService.cancel(paymentRequestId, request, traceId));
  }

  @PostMapping("/webhooks")
  public ResponseEntity<PaymentWebhookResponseDto> handleWebhook(
      @RequestHeader(name = "X-Trace-Id", required = false) String traceId,
      @Valid @RequestBody PaymentWebhookRequestDto request) {
    return ResponseEntity.ok(paymentOperationService.handleWebhook(request, traceId));
  }
}

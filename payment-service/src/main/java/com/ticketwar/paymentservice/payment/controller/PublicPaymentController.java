package com.ticketwar.paymentservice.payment.controller;

import com.ticketwar.paymentservice.config.GatewayIdentityFilter;
import com.ticketwar.paymentservice.payment.checkout.PaymentCheckoutService;
import com.ticketwar.paymentservice.payment.config.PaymentPublicApiProperties;
import com.ticketwar.paymentservice.payment.config.PaymentWebhookProperties;
import com.ticketwar.paymentservice.payment.dto.PaymentWebhookResponseDto;
import com.ticketwar.paymentservice.payment.dto.PublicCheckoutCompleteRequestDto;
import com.ticketwar.paymentservice.payment.dto.PublicCheckoutCompleteResponseDto;
import com.ticketwar.paymentservice.payment.dto.PublicCheckoutPrepareRequestDto;
import com.ticketwar.paymentservice.payment.dto.PublicCheckoutPrepareResponseDto;
import com.ticketwar.paymentservice.payment.dto.PublicPaymentActionRequestDto;
import com.ticketwar.paymentservice.payment.dto.PublicPaymentBatchActionRequestDto;
import com.ticketwar.paymentservice.payment.dto.PublicPaymentBatchEntryRequestDto;
import com.ticketwar.paymentservice.payment.dto.PublicPaymentBatchEntryResponseDto;
import com.ticketwar.paymentservice.payment.dto.PublicPaymentBatchResultResponseDto;
import com.ticketwar.paymentservice.payment.dto.PublicPaymentEntryRequestDto;
import com.ticketwar.paymentservice.payment.dto.PublicPaymentEntryResponseDto;
import com.ticketwar.paymentservice.payment.dto.PublicPaymentReceiptResponseDto;
import com.ticketwar.paymentservice.payment.dto.PublicPaymentResultResponseDto;
import com.ticketwar.paymentservice.payment.dto.PublicRefundablePaymentListResponseDto;
import com.ticketwar.paymentservice.payment.entry.PaymentEntryService;
import com.ticketwar.paymentservice.payment.service.PaymentOperationService;
import com.ticketwar.paymentservice.payment.toss.TossCheckoutService;
import com.ticketwar.paymentservice.payment.webhook.PaymentWebhookService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/payments")
public class PublicPaymentController {
  private final PaymentOperationService paymentOperationService;
  private final PaymentPublicApiProperties publicApiProperties;
  private final PaymentCheckoutService paymentCheckoutService;
  private final PaymentEntryService paymentEntryService;
  private final PaymentWebhookService paymentWebhookService;
  private final PaymentWebhookProperties paymentWebhookProperties;
  private TossCheckoutService tossCheckoutService;

  @org.springframework.beans.factory.annotation.Autowired
  void setTossCheckoutService(TossCheckoutService service) {
    tossCheckoutService = service;
  }

  public PublicPaymentController(
      PaymentOperationService paymentOperationService,
      PaymentPublicApiProperties publicApiProperties,
      PaymentCheckoutService paymentCheckoutService,
      PaymentEntryService paymentEntryService,
      PaymentWebhookService paymentWebhookService,
      PaymentWebhookProperties paymentWebhookProperties) {
    this.paymentOperationService = paymentOperationService;
    this.publicApiProperties = publicApiProperties;
    this.paymentCheckoutService = paymentCheckoutService;
    this.paymentEntryService = paymentEntryService;
    this.paymentWebhookService = paymentWebhookService;
    this.paymentWebhookProperties = paymentWebhookProperties;
  }

  @PostMapping("/entry")
  public ResponseEntity<PublicPaymentEntryResponseDto> entry(
      @RequestAttribute(GatewayIdentityFilter.USER_ID_ATTRIBUTE) Long userId,
      @RequestHeader(name = "X-Authenticated-Game-Id") Long authenticatedGameId,
      @Valid @RequestBody PublicPaymentEntryRequestDto request) {
    requireActiveSelectionGame(request.gameId(), authenticatedGameId);
    return ResponseEntity.ok(paymentEntryService.entry(userId, request));
  }

  @PostMapping("/entry/batch")
  public ResponseEntity<PublicPaymentBatchEntryResponseDto> entryBatch(
      @RequestAttribute(GatewayIdentityFilter.USER_ID_ATTRIBUTE) Long userId,
      @RequestHeader(name = "X-Authenticated-Game-Id") Long authenticatedGameId,
      @Valid @RequestBody PublicPaymentBatchEntryRequestDto request) {
    requireActiveSelectionGame(request.gameId(), authenticatedGameId);
    return ResponseEntity.ok(paymentEntryService.entryBatch(userId, request));
  }

  @PostMapping("/entry/held/batch")
  public ResponseEntity<PublicPaymentBatchEntryResponseDto> entryHeldBatch(
      @RequestAttribute(GatewayIdentityFilter.USER_ID_ATTRIBUTE) Long userId,
      @Valid @RequestBody PublicPaymentBatchEntryRequestDto request) {
    return ResponseEntity.ok(paymentEntryService.entryHeldBatch(userId, request));
  }

  @PostMapping("/webhook")
  public ResponseEntity<PaymentWebhookResponseDto> webhook(
      @RequestBody String rawBody, @RequestHeader HttpHeaders headers) {
    return ResponseEntity.ok(
        paymentWebhookService.handle(
            rawBody,
            headers.getFirst(paymentWebhookProperties.getTimestampHeader()),
            headers.getFirst(paymentWebhookProperties.getSignatureHeader()),
            headers.getFirst("X-Trace-Id")));
  }

  @PostMapping("/checkout/prepare")
  public ResponseEntity<PublicCheckoutPrepareResponseDto> prepareCheckout(
      @RequestAttribute(GatewayIdentityFilter.USER_ID_ATTRIBUTE) Long userId,
      @Valid @RequestBody PublicCheckoutPrepareRequestDto request) {
    return ResponseEntity.ok(paymentCheckoutService.prepare(userId, request));
  }

  @PostMapping("/checkout/complete")
  public ResponseEntity<PublicCheckoutCompleteResponseDto> completeCheckout(
      @RequestAttribute(GatewayIdentityFilter.USER_ID_ATTRIBUTE) Long userId,
      @RequestBody PublicCheckoutCompleteRequestDto request,
      @RequestHeader(name = "X-Trace-Id", required = false) String traceId) {
    return ResponseEntity.ok(paymentCheckoutService.complete(userId, request, traceId));
  }

  @GetMapping("/{paymentRequestId}/receipt")
  public ResponseEntity<PublicPaymentReceiptResponseDto> receipt(
      @RequestAttribute(GatewayIdentityFilter.USER_ID_ATTRIBUTE) Long userId,
      @PathVariable String paymentRequestId) {
    return ResponseEntity.ok(paymentOperationService.getReceipt(userId, paymentRequestId));
  }

  @GetMapping("/refundable")
  public ResponseEntity<PublicRefundablePaymentListResponseDto> refundablePayments(
      @RequestAttribute(GatewayIdentityFilter.USER_ID_ATTRIBUTE) Long userId,
      @RequestParam(required = false) Long gameId) {
    return ResponseEntity.ok(paymentOperationService.getRefundablePayments(userId, gameId));
  }

  @PostMapping("/{paymentRequestId}/success")
  public ResponseEntity<PublicPaymentResultResponseDto> succeed(
      @RequestAttribute(GatewayIdentityFilter.USER_ID_ATTRIBUTE) Long userId,
      @PathVariable String paymentRequestId,
      @RequestHeader(name = "X-Trace-Id", required = false) String traceId) {
    requireSandboxActions();
    return ResponseEntity.ok(
        paymentOperationService.succeedForUser(userId, paymentRequestId, traceId));
  }

  @PostMapping("/{paymentRequestId}/fail")
  public ResponseEntity<PublicPaymentResultResponseDto> fail(
      @RequestAttribute(GatewayIdentityFilter.USER_ID_ATTRIBUTE) Long userId,
      @PathVariable String paymentRequestId,
      @RequestBody(required = false) PublicPaymentActionRequestDto request,
      @RequestHeader(name = "X-Trace-Id", required = false) String traceId) {
    requireSandboxActions();
    return ResponseEntity.ok(
        paymentOperationService.failForUser(
            userId, paymentRequestId, request == null ? null : request.reason(), traceId));
  }

  @PostMapping("/{paymentRequestId}/cancel")
  public ResponseEntity<PublicPaymentResultResponseDto> cancel(
      @RequestAttribute(GatewayIdentityFilter.USER_ID_ATTRIBUTE) Long userId,
      @PathVariable String paymentRequestId,
      @RequestBody(required = false) PublicPaymentActionRequestDto request,
      @RequestHeader(name = "X-Trace-Id", required = false) String traceId) {
    if (tossCheckoutService != null && tossCheckoutService.ownsPayment(paymentRequestId)) {
      return ResponseEntity.ok(
          tossCheckoutService
              .cancel(
                  userId,
                  List.of(paymentRequestId),
                  request == null ? null : request.reason(),
                  traceId)
              .payments()
              .getFirst());
    }
    requireSandboxActions();
    return ResponseEntity.ok(
        paymentOperationService.cancelForUser(
            userId, paymentRequestId, request == null ? null : request.reason(), traceId));
  }

  @PostMapping("/success/batch")
  public ResponseEntity<PublicPaymentBatchResultResponseDto> succeedBatch(
      @RequestAttribute(GatewayIdentityFilter.USER_ID_ATTRIBUTE) Long userId,
      @Valid @RequestBody PublicPaymentBatchActionRequestDto request,
      @RequestHeader(name = "X-Trace-Id", required = false) String traceId) {
    requireSandboxActions();
    List<PublicPaymentResultResponseDto> results =
        request.paymentRequestIds().stream()
            .map(
                paymentRequestId ->
                    paymentOperationService.succeedForUser(userId, paymentRequestId, traceId))
            .toList();
    return ResponseEntity.ok(new PublicPaymentBatchResultResponseDto(results));
  }

  @PostMapping("/fail/batch")
  public ResponseEntity<PublicPaymentBatchResultResponseDto> failBatch(
      @RequestAttribute(GatewayIdentityFilter.USER_ID_ATTRIBUTE) Long userId,
      @Valid @RequestBody PublicPaymentBatchActionRequestDto request,
      @RequestHeader(name = "X-Trace-Id", required = false) String traceId) {
    requireSandboxActions();
    List<PublicPaymentResultResponseDto> results =
        request.paymentRequestIds().stream()
            .map(
                paymentRequestId ->
                    paymentOperationService.failForUser(
                        userId, paymentRequestId, request.reason(), traceId))
            .toList();
    return ResponseEntity.ok(new PublicPaymentBatchResultResponseDto(results));
  }

  @PostMapping("/cancel/batch")
  public ResponseEntity<PublicPaymentBatchResultResponseDto> cancelBatch(
      @RequestAttribute(GatewayIdentityFilter.USER_ID_ATTRIBUTE) Long userId,
      @Valid @RequestBody PublicPaymentBatchActionRequestDto request,
      @RequestHeader(name = "X-Trace-Id", required = false) String traceId) {
    if (tossCheckoutService != null
        && request.paymentRequestIds().stream().anyMatch(tossCheckoutService::ownsPayment)) {
      return ResponseEntity.ok(
          tossCheckoutService.cancel(
              userId, request.paymentRequestIds(), request.reason(), traceId));
    }
    requireSandboxActions();
    List<PublicPaymentResultResponseDto> results =
        request.paymentRequestIds().stream()
            .map(
                paymentRequestId ->
                    paymentOperationService.cancelForUser(
                        userId, paymentRequestId, request.reason(), traceId))
            .toList();
    return ResponseEntity.ok(new PublicPaymentBatchResultResponseDto(results));
  }

  private void requireSandboxActions() {
    if (!publicApiProperties.isSandboxActionsEnabled()) {
      throw new org.springframework.web.server.ResponseStatusException(
          HttpStatus.FORBIDDEN, "Client payment result actions are disabled.");
    }
  }

  private void requireActiveSelectionGame(Long requestedGameId, Long authenticatedGameId) {
    if (authenticatedGameId == null || !authenticatedGameId.equals(requestedGameId)) {
      throw new org.springframework.web.server.ResponseStatusException(
          HttpStatus.FORBIDDEN, "Active seat selection is required for this game.");
    }
  }
}

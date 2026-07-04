package com.ticketwar.backend.payment.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ticketwar.backend.global.exception.BusinessException;
import com.ticketwar.backend.integration.reporting.OperationalMetricsPort;
import com.ticketwar.backend.payment.config.PaymentWebhookProperties;
import com.ticketwar.backend.payment.dto.PaymentResultResponseDto;
import com.ticketwar.backend.payment.dto.PaymentWebhookEventType;
import com.ticketwar.backend.payment.dto.PaymentWebhookRequestDto;
import com.ticketwar.backend.payment.dto.PaymentWebhookResponseDto;
import com.ticketwar.backend.payment.entity.PaymentProviderMetadata;
import com.ticketwar.backend.payment.exception.PaymentErrorCode;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PaymentWebhookService {

  private static final Logger log = LoggerFactory.getLogger(PaymentWebhookService.class);

  private final PaymentWebhookProperties properties;
  private final PaymentWebhookSignatureVerifier signatureVerifier;
  private final PaymentWebhookEventStore eventStore;
  private final PaymentService paymentService;
  private final OperationalMetricsPort operationalMetricsPort;
  private final ObjectMapper objectMapper = new ObjectMapper();

  public PaymentWebhookService(
      PaymentWebhookProperties properties,
      PaymentWebhookSignatureVerifier signatureVerifier,
      PaymentWebhookEventStore eventStore,
      PaymentService paymentService,
      OperationalMetricsPort operationalMetricsPort) {
    this.properties = properties;
    this.signatureVerifier = signatureVerifier;
    this.eventStore = eventStore;
    this.paymentService = paymentService;
    this.operationalMetricsPort = operationalMetricsPort;
  }

  @Transactional
  public PaymentWebhookResponseDto handle(HttpServletRequest request, String rawBody) {
    if (!properties.isEnabled()) {
      throw new BusinessException(PaymentErrorCode.PAYMENT_WEBHOOK_DISABLED);
    }

    String timestampHeader = request.getHeader(properties.getTimestampHeader());
    String signatureHeader = request.getHeader(properties.getSignatureHeader());
    signatureVerifier.verify(rawBody, timestampHeader, signatureHeader);

    PaymentWebhookRequestDto webhookRequest = parseRequest(rawBody);
    validateWebhookRequest(webhookRequest);
    PaymentWebhookEventType eventType = PaymentWebhookEventType.from(webhookRequest.eventType());

    PaymentService.WebhookApplyResult result;
    boolean processingAcquired = eventStore.markProcessingIfAbsent(webhookRequest.eventId());
    if (!processingAcquired) {
      operationalMetricsPort.webhookDuplicate();
      result =
          paymentService.getWebhookSnapshot(webhookRequest.paymentRequestId(), "DUPLICATE_EVENT");
      logWebhookResult(webhookRequest, eventType, result, true);
      return toResponse(webhookRequest, eventType, result, true);
    }

    try {
      result =
          paymentService.applyWebhookEvent(
              webhookRequest.paymentRequestId(),
              eventType,
              webhookRequest.reason(),
              PaymentProviderMetadata.fromCheckout(
                  webhookRequest.providerCode(),
                  webhookRequest.providerTransactionId(),
                  webhookRequest.paymentMethodType(),
                  webhookRequest.paymentMethodLabel(),
                  webhookRequest.receiptNumber(),
                  webhookRequest.supplyAmount(),
                  webhookRequest.vatAmount(),
                  webhookRequest.cashReceiptRequested(),
                  webhookRequest.taxInvoiceRequested()));
      eventStore.markProcessed(webhookRequest.eventId());

      logWebhookResult(webhookRequest, eventType, result, false);
      return toResponse(webhookRequest, eventType, result, false);
    } catch (RuntimeException exception) {
      operationalMetricsPort.webhookFailed();
      eventStore.clearProcessing(webhookRequest.eventId());
      throw exception;
    }
  }

  private PaymentWebhookRequestDto parseRequest(String rawBody) {
    try {
      return objectMapper.readValue(rawBody, PaymentWebhookRequestDto.class);
    } catch (Exception exception) {
      throw new BusinessException(PaymentErrorCode.PAYMENT_WEBHOOK_INVALID_EVENT);
    }
  }

  private void validateWebhookRequest(PaymentWebhookRequestDto request) {
    if (request.eventId() == null
        || request.eventId().isBlank()
        || request.paymentRequestId() == null
        || request.paymentRequestId().isBlank()
        || request.eventType() == null
        || request.eventType().isBlank()) {
      throw new BusinessException(PaymentErrorCode.PAYMENT_WEBHOOK_INVALID_EVENT);
    }
  }

  private PaymentWebhookResponseDto toResponse(
      PaymentWebhookRequestDto webhookRequest,
      PaymentWebhookEventType eventType,
      PaymentService.WebhookApplyResult result,
      boolean duplicate) {
    PaymentResultResponseDto payment = result.paymentResult();
    return new PaymentWebhookResponseDto(
        webhookRequest.eventId(),
        webhookRequest.paymentRequestId(),
        eventType.name(),
        result.applied(),
        duplicate,
        result.ignoredReason(),
        payment.paymentStatus(),
        payment.reservationStatus(),
        payment.seatStatus(),
        payment.respondedAt());
  }

  private void logWebhookResult(
      PaymentWebhookRequestDto request,
      PaymentWebhookEventType eventType,
      PaymentService.WebhookApplyResult result,
      boolean duplicate) {
    log.info(
        "Payment webhook handled: eventId={}, paymentRequestId={}, eventType={}, applied={}, duplicate={}, ignoredReason={}, userId={}, gameId={}, seatId={}, traceId={}",
        request.eventId(),
        request.paymentRequestId(),
        eventType.name(),
        result.applied(),
        duplicate,
        result.ignoredReason(),
        result.userId(),
        result.gameId(),
        result.seatId(),
        MDC.get("traceId"));
  }
}

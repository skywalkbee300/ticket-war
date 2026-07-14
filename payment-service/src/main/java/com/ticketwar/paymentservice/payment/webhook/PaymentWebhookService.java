package com.ticketwar.paymentservice.payment.webhook;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ticketwar.paymentservice.payment.config.PaymentWebhookProperties;
import com.ticketwar.paymentservice.payment.dto.PaymentWebhookRequestDto;
import com.ticketwar.paymentservice.payment.dto.PaymentWebhookResponseDto;
import com.ticketwar.paymentservice.payment.service.PaymentOperationService;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class PaymentWebhookService {

  private final PaymentWebhookProperties properties;
  private final PaymentWebhookSignatureVerifier signatureVerifier;
  private final PaymentOperationService paymentOperationService;
  private final ObjectMapper objectMapper;

  public PaymentWebhookService(
      PaymentWebhookProperties properties,
      PaymentWebhookSignatureVerifier signatureVerifier,
      PaymentOperationService paymentOperationService,
      ObjectMapper objectMapper) {
    this.properties = properties;
    this.signatureVerifier = signatureVerifier;
    this.paymentOperationService = paymentOperationService;
    this.objectMapper = objectMapper;
  }

  @Transactional
  public PaymentWebhookResponseDto handle(
      String rawBody, String timestampHeader, String signatureHeader, String traceId) {
    if (!properties.isEnabled()) {
      throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Payment webhook is disabled.");
    }
    signatureVerifier.verify(rawBody, timestampHeader, signatureHeader);
    PaymentWebhookRequestDto request = parse(rawBody);
    validate(request);
    return paymentOperationService.handleWebhook(request, traceId);
  }

  private PaymentWebhookRequestDto parse(String rawBody) {
    try {
      return objectMapper.readValue(rawBody, PaymentWebhookRequestDto.class);
    } catch (JsonProcessingException exception) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid payment webhook payload.");
    }
  }

  private void validate(PaymentWebhookRequestDto request) {
    if (request.eventId() == null
        || request.eventId().isBlank()
        || request.paymentRequestId() == null
        || request.paymentRequestId().isBlank()
        || request.eventType() == null
        || request.eventType().isBlank()) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid payment webhook payload.");
    }
  }
}

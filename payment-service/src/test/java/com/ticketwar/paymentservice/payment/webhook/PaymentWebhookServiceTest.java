package com.ticketwar.paymentservice.payment.webhook;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ticketwar.paymentservice.payment.config.PaymentWebhookProperties;
import com.ticketwar.paymentservice.payment.dto.PaymentWebhookRequestDto;
import com.ticketwar.paymentservice.payment.dto.PaymentWebhookResponseDto;
import com.ticketwar.paymentservice.payment.service.PaymentOperationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

@ExtendWith(MockitoExtension.class)
class PaymentWebhookServiceTest {

  @Mock private PaymentWebhookSignatureVerifier signatureVerifier;
  @Mock private PaymentOperationService paymentOperationService;

  private PaymentWebhookProperties properties;
  private PaymentWebhookService service;

  @BeforeEach
  void setUp() {
    properties = new PaymentWebhookProperties();
    service =
        new PaymentWebhookService(
            properties, signatureVerifier, paymentOperationService, new ObjectMapper());
  }

  @Test
  void handle_shouldVerifyAndDelegateParsedEvent() {
    String rawBody =
        "{\"eventId\":\"event-1\",\"paymentRequestId\":\"pay-1\",\"eventType\":\"PAYMENT_SUCCEEDED\"}";
    PaymentWebhookResponseDto expected =
        new PaymentWebhookResponseDto(
            "event-1", "pay-1", "PAYMENT_SUCCEEDED", true, false, null, "SUCCESS", null);
    when(paymentOperationService.handleWebhook(
            new PaymentWebhookRequestDto("event-1", "pay-1", "PAYMENT_SUCCEEDED", null, null),
            "trace-1"))
        .thenReturn(expected);

    PaymentWebhookResponseDto actual = service.handle(rawBody, "timestamp", "signature", "trace-1");

    assertThat(actual).isEqualTo(expected);
    verify(signatureVerifier).verify(rawBody, "timestamp", "signature");
    verify(paymentOperationService)
        .handleWebhook(
            new PaymentWebhookRequestDto("event-1", "pay-1", "PAYMENT_SUCCEEDED", null, null),
            "trace-1");
  }

  @Test
  void handle_shouldHideDisabledWebhookEndpoint() {
    properties.setEnabled(false);

    assertThatThrownBy(() -> service.handle("{}", "timestamp", "signature", "trace-1"))
        .isInstanceOf(ResponseStatusException.class)
        .extracting(exception -> ((ResponseStatusException) exception).getStatusCode())
        .isEqualTo(HttpStatus.NOT_FOUND);
  }
}

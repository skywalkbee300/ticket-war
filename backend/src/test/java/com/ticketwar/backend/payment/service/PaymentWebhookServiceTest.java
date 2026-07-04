package com.ticketwar.backend.payment.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ticketwar.backend.global.exception.BusinessException;
import com.ticketwar.backend.integration.reporting.OperationalMetricsPort;
import com.ticketwar.backend.payment.config.PaymentWebhookProperties;
import com.ticketwar.backend.payment.dto.PaymentResultResponseDto;
import com.ticketwar.backend.payment.dto.PaymentWebhookEventType;
import com.ticketwar.backend.payment.dto.PaymentWebhookResponseDto;
import com.ticketwar.backend.payment.entity.PaymentProviderMetadata;
import com.ticketwar.backend.payment.exception.PaymentErrorCode;
import jakarta.servlet.http.HttpServletRequest;
import java.time.OffsetDateTime;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class PaymentWebhookServiceTest {

  @Mock private PaymentWebhookSignatureVerifier signatureVerifier;
  @Mock private PaymentWebhookEventStore eventStore;
  @Mock private PaymentService paymentService;
  @Mock private OperationalMetricsPort operationalMetricsPort;

  private PaymentWebhookProperties properties;
  private PaymentWebhookService webhookService;

  @BeforeEach
  void setUp() {
    properties = new PaymentWebhookProperties();
    properties.setEnabled(true);
    properties.setSecret("test-payment-webhook-secret");
    webhookService =
        new PaymentWebhookService(
            properties, signatureVerifier, eventStore, paymentService, operationalMetricsPort);
  }

  @Test
  void handle_shouldApplyWebhook_whenEventIsNew() {
    HttpServletRequest request = mockRequest();
    String rawBody =
        "{\"eventId\":\"evt_1\",\"paymentRequestId\":\"pay_1\",\"eventType\":\"PAYMENT_SUCCEEDED\"}";
    PaymentService.WebhookApplyResult applyResult = webhookResult(true, null, "SUCCESS");

    when(eventStore.markProcessingIfAbsent("evt_1")).thenReturn(true);
    when(paymentService.applyWebhookEvent(
            eq("pay_1"),
            eq(PaymentWebhookEventType.PAYMENT_SUCCEEDED),
            eq(null),
            any(PaymentProviderMetadata.class)))
        .thenReturn(applyResult);

    PaymentWebhookResponseDto response = webhookService.handle(request, rawBody);

    assertTrue(response.applied());
    assertFalse(response.duplicate());
    assertEquals("SUCCESS", response.paymentStatus());
    verify(signatureVerifier).verify(rawBody, "1712289600", "sha256=signature");
    verify(eventStore).markProcessed("evt_1");
    verify(paymentService)
        .applyWebhookEvent(
            eq("pay_1"),
            eq(PaymentWebhookEventType.PAYMENT_SUCCEEDED),
            eq(null),
            any(PaymentProviderMetadata.class));
  }

  @Test
  void handle_shouldReturnDuplicateResponse_whenEventAlreadyProcessed() {
    HttpServletRequest request = mockRequest();
    String rawBody =
        "{\"eventId\":\"evt_dup\",\"paymentRequestId\":\"pay_1\",\"eventType\":\"PAYMENT_SUCCEEDED\"}";
    PaymentService.WebhookApplyResult snapshot = webhookResult(false, "DUPLICATE_EVENT", "SUCCESS");

    when(eventStore.markProcessingIfAbsent("evt_dup")).thenReturn(false);
    when(paymentService.getWebhookSnapshot("pay_1", "DUPLICATE_EVENT")).thenReturn(snapshot);

    PaymentWebhookResponseDto response = webhookService.handle(request, rawBody);

    assertFalse(response.applied());
    assertTrue(response.duplicate());
    assertEquals("DUPLICATE_EVENT", response.ignoredReason());
    verify(eventStore, never()).markProcessed("evt_dup");
    verify(eventStore, never()).clearProcessing("evt_dup");
    verify(paymentService, never())
        .applyWebhookEvent("pay_1", PaymentWebhookEventType.PAYMENT_SUCCEEDED, null);
  }

  @Test
  void handle_shouldThrowWhenWebhookDisabled() {
    HttpServletRequest request = org.mockito.Mockito.mock(HttpServletRequest.class);
    properties.setEnabled(false);

    BusinessException exception =
        assertThrows(
            BusinessException.class,
            () ->
                webhookService.handle(
                    request,
                    "{\"eventId\":\"evt_1\",\"paymentRequestId\":\"pay_1\",\"eventType\":\"PAYMENT_SUCCEEDED\"}"));

    assertEquals(PaymentErrorCode.PAYMENT_WEBHOOK_DISABLED, exception.getErrorCode());
  }

  @Test
  void handle_shouldApplyCancelledWebhook_whenEventTypeIsPaymentCancelled() {
    HttpServletRequest request = mockRequest();
    String rawBody =
        "{\"eventId\":\"evt_cancel_1\",\"paymentRequestId\":\"pay_1\",\"eventType\":\"PAYMENT_CANCELLED\",\"reason\":\"pg 취소\"}";
    PaymentService.WebhookApplyResult applyResult = webhookResult(true, null, "CANCELLED");

    when(eventStore.markProcessingIfAbsent("evt_cancel_1")).thenReturn(true);
    when(paymentService.applyWebhookEvent(
            eq("pay_1"),
            eq(PaymentWebhookEventType.PAYMENT_CANCELLED),
            eq("pg 취소"),
            any(PaymentProviderMetadata.class)))
        .thenReturn(applyResult);

    PaymentWebhookResponseDto response = webhookService.handle(request, rawBody);

    assertTrue(response.applied());
    assertEquals("PAYMENT_CANCELLED", response.eventType());
    assertEquals("CANCELLED", response.paymentStatus());
    verify(paymentService)
        .applyWebhookEvent(
            eq("pay_1"),
            eq(PaymentWebhookEventType.PAYMENT_CANCELLED),
            eq("pg 취소"),
            any(PaymentProviderMetadata.class));
    verify(eventStore).markProcessed("evt_cancel_1");
  }

  @Test
  void handle_shouldClearProcessing_whenApplyFails() {
    HttpServletRequest request = mockRequest();
    String rawBody =
        "{\"eventId\":\"evt_fail_1\",\"paymentRequestId\":\"pay_1\",\"eventType\":\"PAYMENT_SUCCEEDED\"}";
    when(eventStore.markProcessingIfAbsent("evt_fail_1")).thenReturn(true);
    when(paymentService.applyWebhookEvent(
            eq("pay_1"),
            eq(PaymentWebhookEventType.PAYMENT_SUCCEEDED),
            eq(null),
            any(PaymentProviderMetadata.class)))
        .thenThrow(new BusinessException(PaymentErrorCode.PAYMENT_NOT_FOUND));

    BusinessException exception =
        assertThrows(BusinessException.class, () -> webhookService.handle(request, rawBody));

    assertEquals(PaymentErrorCode.PAYMENT_NOT_FOUND, exception.getErrorCode());
    verify(eventStore).clearProcessing("evt_fail_1");
    verify(eventStore, never()).markProcessed("evt_fail_1");
  }

  private HttpServletRequest mockRequest() {
    HttpServletRequest request = org.mockito.Mockito.mock(HttpServletRequest.class);
    when(request.getHeader(properties.getTimestampHeader())).thenReturn("1712289600");
    when(request.getHeader(properties.getSignatureHeader())).thenReturn("sha256=signature");
    return request;
  }

  private PaymentService.WebhookApplyResult webhookResult(
      boolean applied, String ignoredReason, String paymentStatus) {
    PaymentResultResponseDto paymentResult =
        new PaymentResultResponseDto(
            "pay_1",
            paymentStatus,
            "CONFIRMED",
            "BOOKED",
            OffsetDateTime.parse("2026-04-05T12:30:00+09:00"));
    return new PaymentService.WebhookApplyResult(
        paymentResult, applied, ignoredReason, 10L, 1L, 101L);
  }
}

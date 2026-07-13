package com.ticketwar.paymentservice.payment.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ticketwar.paymentservice.payment.checkout.PaymentCheckoutService;
import com.ticketwar.paymentservice.payment.config.PaymentPublicApiProperties;
import com.ticketwar.paymentservice.payment.config.PaymentWebhookProperties;
import com.ticketwar.paymentservice.payment.dto.PaymentWebhookResponseDto;
import com.ticketwar.paymentservice.payment.dto.PublicPaymentEntryRequestDto;
import com.ticketwar.paymentservice.payment.dto.PublicPaymentEntryResponseDto;
import com.ticketwar.paymentservice.payment.dto.PublicPaymentResultResponseDto;
import com.ticketwar.paymentservice.payment.entry.PaymentEntryService;
import com.ticketwar.paymentservice.payment.service.PaymentOperationService;
import com.ticketwar.paymentservice.payment.webhook.PaymentWebhookService;
import java.time.OffsetDateTime;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpHeaders;

@ExtendWith(MockitoExtension.class)
class PublicPaymentControllerTest {

  @Mock private PaymentOperationService paymentOperationService;
  @Mock private PaymentCheckoutService paymentCheckoutService;
  @Mock private PaymentEntryService paymentEntryService;
  @Mock private PaymentWebhookService paymentWebhookService;

  private PaymentPublicApiProperties properties;
  private PaymentWebhookProperties webhookProperties;
  private PublicPaymentController controller;

  @BeforeEach
  void setUp() {
    properties = new PaymentPublicApiProperties();
    webhookProperties = new PaymentWebhookProperties();
    controller =
        new PublicPaymentController(
            paymentOperationService,
            properties,
            paymentCheckoutService,
            paymentEntryService,
            paymentWebhookService,
            webhookProperties);
  }

  @Test
  void succeed_shouldRejectClientResultWhenSandboxActionsDisabled() {
    assertThatThrownBy(() -> controller.succeed(1L, "pay-1", "trace-1"))
        .hasMessageContaining("Client payment result actions are disabled");
  }

  @Test
  void succeed_shouldDelegateVerifiedUserWhenSandboxActionsEnabled() {
    properties.setSandboxActionsEnabled(true);
    PublicPaymentResultResponseDto result =
        new PublicPaymentResultResponseDto(
            "pay-1",
            "SUCCESS",
            "CONFIRMED",
            "BOOKED",
            OffsetDateTime.parse("2026-07-13T00:00:00Z"));
    when(paymentOperationService.succeedForUser(1L, "pay-1", "trace-1")).thenReturn(result);

    var response = controller.succeed(1L, "pay-1", "trace-1");

    assertThat(response.getBody()).isEqualTo(result);
    verify(paymentOperationService).succeedForUser(1L, "pay-1", "trace-1");
  }

  @Test
  void webhook_shouldReadConfiguredHeadersAndDelegate() {
    webhookProperties.setTimestampHeader("X-Provider-Timestamp");
    webhookProperties.setSignatureHeader("X-Provider-Signature");
    HttpHeaders headers = new HttpHeaders();
    headers.add("X-Provider-Timestamp", "1783900800");
    headers.add("X-Provider-Signature", "signature");
    headers.add("X-Trace-Id", "trace-1");
    PaymentWebhookResponseDto result =
        new PaymentWebhookResponseDto(
            "event-1", "pay-1", "PAYMENT_SUCCEEDED", true, false, null, "SUCCESS", null);
    when(paymentWebhookService.handle("{}", "1783900800", "signature", "trace-1"))
        .thenReturn(result);

    var response = controller.webhook("{}", headers);

    assertThat(response.getBody()).isEqualTo(result);
    verify(paymentWebhookService).handle("{}", "1783900800", "signature", "trace-1");
  }

  @Test
  void entry_shouldRequireActiveSeatSelectionForRequestedGame() {
    PublicPaymentEntryRequestDto request =
        new PublicPaymentEntryRequestDto(10L, 20L, 12000, "key-1", "ADULT", null, "MOBILE_QR");
    PublicPaymentEntryResponseDto result =
        new PublicPaymentEntryResponseDto(
            "pay-1", 30L, 20L, "READY", "PAYMENT_PENDING", "HELD", null);
    when(paymentEntryService.entry(1L, request)).thenReturn(result);

    var response = controller.entry(1L, 10L, request);

    assertThat(response.getBody()).isEqualTo(result);
    verify(paymentEntryService).entry(1L, request);
  }

  @Test
  void entry_shouldRejectMismatchedActiveSeatSelectionGame() {
    PublicPaymentEntryRequestDto request =
        new PublicPaymentEntryRequestDto(10L, 20L, 12000, "key-1", "ADULT", null, "MOBILE_QR");

    assertThatThrownBy(() -> controller.entry(1L, 99L, request))
        .hasMessageContaining("Active seat selection is required");
  }
}

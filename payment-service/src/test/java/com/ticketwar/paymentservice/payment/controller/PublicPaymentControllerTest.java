package com.ticketwar.paymentservice.payment.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ticketwar.paymentservice.payment.checkout.PaymentCheckoutService;
import com.ticketwar.paymentservice.payment.config.PaymentPublicApiProperties;
import com.ticketwar.paymentservice.payment.dto.PublicPaymentResultResponseDto;
import com.ticketwar.paymentservice.payment.entry.PaymentEntryService;
import com.ticketwar.paymentservice.payment.service.PaymentOperationService;
import java.time.OffsetDateTime;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class PublicPaymentControllerTest {

  @Mock private PaymentOperationService paymentOperationService;
  @Mock private PaymentCheckoutService paymentCheckoutService;
  @Mock private PaymentEntryService paymentEntryService;

  private PaymentPublicApiProperties properties;
  private PublicPaymentController controller;

  @BeforeEach
  void setUp() {
    properties = new PaymentPublicApiProperties();
    controller =
        new PublicPaymentController(
            paymentOperationService, properties, paymentCheckoutService, paymentEntryService);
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
}

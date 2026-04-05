package com.ticketwar.backend.payment.dto;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.ticketwar.backend.global.exception.BusinessException;
import com.ticketwar.backend.payment.exception.PaymentErrorCode;
import org.junit.jupiter.api.Test;

class PaymentWebhookEventTypeTest {

  @Test
  void from_shouldParseCaseInsensitiveValue() {
    PaymentWebhookEventType eventType = PaymentWebhookEventType.from("payment_cancelled");

    assertEquals(PaymentWebhookEventType.PAYMENT_CANCELLED, eventType);
  }

  @Test
  void from_shouldThrowInvalidEvent_whenRawIsBlank() {
    BusinessException exception =
        assertThrows(BusinessException.class, () -> PaymentWebhookEventType.from(" "));

    assertEquals(PaymentErrorCode.PAYMENT_WEBHOOK_INVALID_EVENT, exception.getErrorCode());
  }

  @Test
  void from_shouldThrowInvalidEvent_whenRawIsUnknown() {
    BusinessException exception =
        assertThrows(
            BusinessException.class, () -> PaymentWebhookEventType.from("payment_unknown"));

    assertEquals(PaymentErrorCode.PAYMENT_WEBHOOK_INVALID_EVENT, exception.getErrorCode());
  }
}

package com.ticketwar.backend.payment.dto;

import com.ticketwar.backend.global.exception.BusinessException;
import com.ticketwar.backend.payment.exception.PaymentErrorCode;
import java.util.Locale;

public enum PaymentWebhookEventType {
  PAYMENT_SUCCEEDED,
  PAYMENT_FAILED,
  PAYMENT_CANCELLED;

  public static PaymentWebhookEventType from(String raw) {
    if (raw == null || raw.isBlank()) {
      throw new BusinessException(PaymentErrorCode.PAYMENT_WEBHOOK_INVALID_EVENT);
    }

    try {
      String normalized = raw.trim().toUpperCase(Locale.ROOT).replace('-', '_');
      return PaymentWebhookEventType.valueOf(normalized);
    } catch (IllegalArgumentException exception) {
      throw new BusinessException(PaymentErrorCode.PAYMENT_WEBHOOK_INVALID_EVENT);
    }
  }
}

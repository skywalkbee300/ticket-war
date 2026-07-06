package com.ticketwar.paymentservice.payment.domain;

import java.util.Locale;

public enum PaymentWebhookEventType {
  PAYMENT_SUCCEEDED,
  PAYMENT_FAILED,
  PAYMENT_CANCELLED,
  PAYMENT_TIMEOUT;

  public static PaymentWebhookEventType from(String raw) {
    if (raw == null || raw.isBlank()) {
      throw new IllegalArgumentException("Payment webhook event type is required.");
    }
    try {
      return PaymentWebhookEventType.valueOf(raw.trim().toUpperCase(Locale.ROOT).replace('-', '_'));
    } catch (IllegalArgumentException exception) {
      throw new IllegalArgumentException("Unsupported payment webhook event type: " + raw);
    }
  }
}

package com.ticketwar.paymentservice.payment.domain;

import java.util.Locale;

public enum PaymentMethodType {
  CARD,
  EASY_PAY,
  BANK_TRANSFER,
  VIRTUAL_ACCOUNT,
  CASH,
  POINT,
  OTHER,
  UNKNOWN;

  public static PaymentMethodType from(String value) {
    if (value == null || value.isBlank()) {
      return UNKNOWN;
    }
    try {
      return PaymentMethodType.valueOf(value.trim().toUpperCase(Locale.ROOT));
    } catch (IllegalArgumentException exception) {
      return UNKNOWN;
    }
  }
}

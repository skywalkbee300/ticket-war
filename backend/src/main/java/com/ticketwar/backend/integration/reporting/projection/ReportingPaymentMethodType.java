package com.ticketwar.backend.integration.reporting.projection;

import java.util.Locale;

public enum ReportingPaymentMethodType {
  CARD,
  EASY_PAY,
  BANK_TRANSFER,
  VIRTUAL_ACCOUNT,
  CASH,
  POINT,
  OTHER,
  UNKNOWN;

  public static ReportingPaymentMethodType from(String value) {
    if (value == null || value.isBlank()) {
      return UNKNOWN;
    }
    try {
      return ReportingPaymentMethodType.valueOf(value.trim().toUpperCase(Locale.ROOT));
    } catch (IllegalArgumentException exception) {
      return UNKNOWN;
    }
  }
}

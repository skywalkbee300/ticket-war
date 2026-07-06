package com.ticketwar.backend.integration.reporting.projection;

import java.util.Locale;

public enum ReportingPaymentStatus {
  READY,
  SUCCESS,
  FAILED,
  TIMEOUT,
  CANCELLED,
  UNKNOWN;

  public static ReportingPaymentStatus from(String value) {
    if (value == null || value.isBlank()) {
      return UNKNOWN;
    }
    try {
      return ReportingPaymentStatus.valueOf(value.trim().toUpperCase(Locale.ROOT));
    } catch (IllegalArgumentException exception) {
      return UNKNOWN;
    }
  }
}

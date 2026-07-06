package com.ticketwar.paymentservice.payment.domain;

public enum PaymentStatus {
  READY,
  SUCCESS,
  FAILED,
  CANCELLED,
  TIMEOUT,
  UNKNOWN;

  public boolean isFinalized() {
    return this == SUCCESS || this == FAILED || this == CANCELLED || this == TIMEOUT;
  }

  public static PaymentStatus from(String value) {
    if (value == null || value.isBlank()) {
      return UNKNOWN;
    }
    try {
      return PaymentStatus.valueOf(value.trim().toUpperCase());
    } catch (IllegalArgumentException exception) {
      return UNKNOWN;
    }
  }
}

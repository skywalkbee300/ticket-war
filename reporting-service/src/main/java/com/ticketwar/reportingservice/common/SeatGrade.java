package com.ticketwar.reportingservice.common;

public enum SeatGrade {
  VIP,
  R,
  S,
  A,
  B;

  public static SeatGrade from(String value) {
    if (value == null || value.isBlank()) {
      return B;
    }
    try {
      return SeatGrade.valueOf(value.trim().toUpperCase());
    } catch (IllegalArgumentException ignored) {
      return B;
    }
  }
}

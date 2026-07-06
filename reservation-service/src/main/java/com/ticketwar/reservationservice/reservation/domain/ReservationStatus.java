package com.ticketwar.reservationservice.reservation.domain;

public enum ReservationStatus {
  HOLDING,
  PAYMENT_PENDING,
  CONFIRMED,
  EXPIRED,
  CANCELLED,
  FAILED;

  public static ReservationStatus from(String value) {
    for (ReservationStatus status : values()) {
      if (status.name().equalsIgnoreCase(value)) {
        return status;
      }
    }
    throw new IllegalArgumentException("Unsupported reservation status: " + value);
  }
}

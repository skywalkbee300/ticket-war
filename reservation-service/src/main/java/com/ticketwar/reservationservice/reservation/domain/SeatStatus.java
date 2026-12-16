package com.ticketwar.reservationservice.reservation.domain;

public enum SeatStatus {
  AVAILABLE,
  HELD,
  BOOKED,
  ADMIN_HELD;

  public static SeatStatus from(String value) {
    for (SeatStatus status : values()) {
      if (status.name().equalsIgnoreCase(value)) {
        return status;
      }
    }
    throw new IllegalArgumentException("Unsupported seat status: " + value);
  }
}

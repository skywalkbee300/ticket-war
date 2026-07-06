package com.ticketwar.reservationservice.reservation.domain;

public enum ReservationDomainEventType {
  RESERVATION_CONFIRMED("reservation.confirmed.v1", 1),
  RESERVATION_CANCELLED("reservation.cancelled.v1", 1),
  RESERVATION_EXPIRED("reservation.expired.v1", 1),
  RESERVATION_FAILED("reservation.failed.v1", 1);

  private final String eventType;
  private final int version;

  ReservationDomainEventType(String eventType, int version) {
    this.eventType = eventType;
    this.version = version;
  }

  public String eventType() {
    return eventType;
  }

  public int version() {
    return version;
  }
}

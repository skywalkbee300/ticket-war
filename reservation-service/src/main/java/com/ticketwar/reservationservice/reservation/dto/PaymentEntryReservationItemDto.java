package com.ticketwar.reservationservice.reservation.dto;

import jakarta.validation.constraints.NotNull;

public record PaymentEntryReservationItemDto(
    @NotNull Long seatId,
    @NotNull Integer expectedAmount,
    String ticketType,
    String promotionCode,
    String deliveryMethod,
    Long reservationId) {
  public PaymentEntryReservationItemDto(
      Long seatId,
      Integer expectedAmount,
      String ticketType,
      String promotionCode,
      String deliveryMethod) {
    this(seatId, expectedAmount, ticketType, promotionCode, deliveryMethod, null);
  }
}

package com.ticketwar.reservationservice.reservation.dto;

import jakarta.validation.constraints.NotNull;

public record ReservationHoldRequestDto(
    @NotNull Long gameId,
    @NotNull Long seatId,
    String ticketType,
    String promotionCode,
    String deliveryMethod,
    Integer expectedPriceSnapshot) {}

package com.ticketwar.reservationservice.reservation.dto;

import jakarta.validation.constraints.NotNull;

public record PaymentEntryReservationRequestDto(
    @NotNull Long userId,
    @NotNull Long gameId,
    @NotNull Long seatId,
    @NotNull Integer expectedAmount,
    String ticketType,
    String promotionCode,
    String deliveryMethod) {}

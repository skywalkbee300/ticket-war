package com.ticketwar.reservationservice.reservation.dto;

import jakarta.validation.constraints.NotNull;

public record PaymentEntryReservationItemDto(
    @NotNull Long seatId,
    @NotNull Integer expectedAmount,
    String ticketType,
    String promotionCode,
    String deliveryMethod) {}

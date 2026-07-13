package com.ticketwar.reservationservice.reservation.dto;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;

public record ReservationHoldBatchRequestDto(
    @NotNull Long gameId,
    @NotEmpty @Size(max = 2) List<@NotNull Long> seatIds,
    String ticketType,
    String promotionCode,
    String deliveryMethod,
    Integer expectedPriceSnapshot) {}

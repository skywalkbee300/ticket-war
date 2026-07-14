package com.ticketwar.reservationservice.reservation.dto;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.util.List;

public record PaymentEntryReservationReleaseRequestDto(
    @NotNull Long userId, @NotEmpty List<@NotNull Long> reservationIds) {}

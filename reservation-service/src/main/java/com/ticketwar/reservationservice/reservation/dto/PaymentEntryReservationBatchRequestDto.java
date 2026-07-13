package com.ticketwar.reservationservice.reservation.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;

public record PaymentEntryReservationBatchRequestDto(
    @NotNull Long userId,
    @NotNull Long gameId,
    @NotEmpty @Size(max = 2) List<@Valid PaymentEntryReservationItemDto> items) {}

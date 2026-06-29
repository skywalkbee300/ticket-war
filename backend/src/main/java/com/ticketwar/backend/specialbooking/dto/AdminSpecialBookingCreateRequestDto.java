package com.ticketwar.backend.specialbooking.dto;

import com.ticketwar.backend.booking.entity.BookingChannel;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

public record AdminSpecialBookingCreateRequestDto(
    @NotNull Long gameId,
    @NotNull Long seatId,
    @NotNull Long userId,
    @NotNull BookingChannel channel,
    @PositiveOrZero Integer price,
    @NotBlank String reason) {}

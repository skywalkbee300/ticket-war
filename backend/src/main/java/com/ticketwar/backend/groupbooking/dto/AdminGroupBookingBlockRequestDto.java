package com.ticketwar.backend.groupbooking.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import java.util.List;

public record AdminGroupBookingBlockRequestDto(
    @NotEmpty List<@NotNull Long> seatIds,
    @PositiveOrZero Integer price,
    @Min(1) Integer expiresInMinutes,
    @NotBlank String reason) {}

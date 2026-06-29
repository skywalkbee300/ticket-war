package com.ticketwar.backend.groupbooking.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import java.util.List;

public record AdminGroupBookingAssignRequestDto(
    @NotEmpty List<@NotNull Long> seatIds,
    @PositiveOrZero Integer price,
    @NotBlank String reason) {}

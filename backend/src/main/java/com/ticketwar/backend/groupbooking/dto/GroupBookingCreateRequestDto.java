package com.ticketwar.backend.groupbooking.dto;

import com.ticketwar.backend.game.entity.SeatGrade;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

public record GroupBookingCreateRequestDto(
    @NotNull Long gameId,
    @NotNull @Min(2) @Max(500) Integer requestedSeatCount,
    @Size(max = 30) String preferredSection,
    SeatGrade preferredGrade,
    @PositiveOrZero Integer budgetPerSeat,
    @NotBlank @Size(max = 80) String contactName,
    @NotBlank @Size(max = 40) String contactPhone,
    @Size(max = 1000) String memo) {}

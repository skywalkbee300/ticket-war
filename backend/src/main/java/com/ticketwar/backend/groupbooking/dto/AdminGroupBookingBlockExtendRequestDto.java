package com.ticketwar.backend.groupbooking.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;

public record AdminGroupBookingBlockExtendRequestDto(
    @Min(1) Integer expiresInMinutes, @NotBlank String reason) {}

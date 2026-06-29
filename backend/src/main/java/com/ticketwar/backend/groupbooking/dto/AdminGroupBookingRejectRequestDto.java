package com.ticketwar.backend.groupbooking.dto;

import jakarta.validation.constraints.NotBlank;

public record AdminGroupBookingRejectRequestDto(@NotBlank String reason) {}

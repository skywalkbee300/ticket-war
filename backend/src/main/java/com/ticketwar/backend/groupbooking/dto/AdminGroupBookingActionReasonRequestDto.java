package com.ticketwar.backend.groupbooking.dto;

import jakarta.validation.constraints.NotBlank;

public record AdminGroupBookingActionReasonRequestDto(@NotBlank String reason) {}

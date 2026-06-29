package com.ticketwar.backend.specialbooking.dto;

import jakarta.validation.constraints.NotBlank;

public record AdminSpecialBookingCancelRequestDto(@NotBlank String reason) {}

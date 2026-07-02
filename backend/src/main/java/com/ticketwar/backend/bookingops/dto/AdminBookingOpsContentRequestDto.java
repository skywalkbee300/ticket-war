package com.ticketwar.backend.bookingops.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record AdminBookingOpsContentRequestDto(
    @NotBlank @Size(max = 40) String contentType,
    @NotBlank @Size(max = 120) String contentKey,
    @NotBlank @Size(max = 160) String title,
    @NotBlank @Size(max = 4000) String body,
    @Size(max = 500) String imageUrl,
    @NotBlank @Size(max = 30) String targetScreen,
    @NotNull Integer priority,
    @NotNull Boolean active) {}

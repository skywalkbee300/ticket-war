package com.ticketwar.backend.bookingops.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.OffsetDateTime;

public record AdminBookingOpsNoticeRequestDto(
    @NotBlank @Size(max = 120) String title,
    @NotBlank @Size(max = 5000) String message,
    @NotBlank @Size(max = 30) String targetScreen,
    int priority,
    @NotNull OffsetDateTime startsAt,
    @NotNull OffsetDateTime endsAt,
    boolean active) {}

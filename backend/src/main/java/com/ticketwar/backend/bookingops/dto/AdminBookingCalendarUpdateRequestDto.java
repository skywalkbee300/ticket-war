package com.ticketwar.backend.bookingops.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.OffsetDateTime;

public record AdminBookingCalendarUpdateRequestDto(
    @NotNull OffsetDateTime startsAt, @Size(max = 500) String reason) {}

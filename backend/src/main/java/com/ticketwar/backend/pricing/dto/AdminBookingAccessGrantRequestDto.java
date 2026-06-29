package com.ticketwar.backend.pricing.dto;

import com.ticketwar.backend.booking.entity.BookingAudienceType;
import jakarta.validation.constraints.NotNull;
import java.time.OffsetDateTime;

public record AdminBookingAccessGrantRequestDto(
    @NotNull Long userId,
    Long gameId,
    @NotNull BookingAudienceType audienceType,
    @NotNull OffsetDateTime startsAt,
    @NotNull OffsetDateTime endsAt,
    Boolean active) {}

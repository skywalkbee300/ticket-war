package com.ticketwar.backend.pricing.dto;

import com.ticketwar.backend.booking.entity.BookingAudienceType;
import java.time.OffsetDateTime;

public record AdminBookingAccessGrantResponseDto(
    Long grantId,
    Long userId,
    Long gameId,
    BookingAudienceType audienceType,
    OffsetDateTime startsAt,
    OffsetDateTime endsAt,
    Boolean active) {}

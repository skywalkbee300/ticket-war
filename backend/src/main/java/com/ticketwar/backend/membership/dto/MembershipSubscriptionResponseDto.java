package com.ticketwar.backend.membership.dto;

import com.ticketwar.backend.booking.entity.BookingAudienceType;
import com.ticketwar.backend.membership.entity.MembershipSubscriptionStatus;
import java.time.OffsetDateTime;
import java.util.List;

public record MembershipSubscriptionResponseDto(
    Long id,
    String planCode,
    String planName,
    OffsetDateTime startsAt,
    OffsetDateTime endsAt,
    MembershipSubscriptionStatus status,
    List<BookingAudienceType> benefits,
    String teamCode,
    String teamName,
    Integer seasonYear) {}

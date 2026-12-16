package com.ticketwar.backend.membership.dto;

import com.ticketwar.backend.booking.entity.BookingAudienceType;
import java.time.OffsetDateTime;
import java.util.List;

public record MembershipPlanResponseDto(
    Long id,
    String code,
    String name,
    String description,
    Integer price,
    Integer durationDays,
    Boolean active,
    List<BookingAudienceType> benefits,
    Boolean subscribed,
    OffsetDateTime subscriptionEndsAt,
    Integer seasonYear,
    OffsetDateTime seasonStartsAt,
    OffsetDateTime seasonEndsAt,
    String teamCode,
    String teamName) {}

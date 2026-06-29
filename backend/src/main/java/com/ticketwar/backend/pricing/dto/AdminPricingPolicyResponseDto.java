package com.ticketwar.backend.pricing.dto;

import com.ticketwar.backend.booking.entity.BookingChannel;
import com.ticketwar.backend.game.entity.SeatGrade;
import com.ticketwar.backend.pricing.entity.DiscountType;
import com.ticketwar.backend.pricing.entity.TicketType;

public record AdminPricingPolicyResponseDto(
    Long policyId,
    String name,
    Long gameId,
    String section,
    SeatGrade grade,
    BookingChannel bookingChannel,
    TicketType ticketType,
    Integer basePriceOverride,
    DiscountType discountType,
    Integer discountValue,
    Boolean active,
    Integer priority) {}

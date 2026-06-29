package com.ticketwar.backend.pricing.dto;

import com.ticketwar.backend.booking.entity.BookingChannel;
import com.ticketwar.backend.game.entity.SeatGrade;
import com.ticketwar.backend.pricing.entity.DiscountType;
import com.ticketwar.backend.pricing.entity.TicketType;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;

public record AdminPricingPolicyRequestDto(
    @NotBlank String name,
    Long gameId,
    String section,
    SeatGrade grade,
    BookingChannel bookingChannel,
    TicketType ticketType,
    @Min(0) Integer basePriceOverride,
    DiscountType discountType,
    @Min(0) Integer discountValue,
    Boolean active,
    Integer priority) {}

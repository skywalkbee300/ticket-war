package com.ticketwar.backend.pricing.service;

import com.ticketwar.backend.pricing.entity.DiscountType;
import com.ticketwar.backend.pricing.entity.TicketType;

public record PricingQuote(
    Integer basePrice,
    Integer discountAmount,
    Integer finalPrice,
    TicketType ticketType,
    DiscountType discountType,
    String policyName,
    Long policyId) {}

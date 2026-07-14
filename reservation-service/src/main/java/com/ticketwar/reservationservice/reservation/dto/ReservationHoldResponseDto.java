package com.ticketwar.reservationservice.reservation.dto;

import java.time.OffsetDateTime;

public record ReservationHoldResponseDto(
    Long reservationId,
    Long gameId,
    Long seatId,
    String seatStatus,
    OffsetDateTime holdExpiresAt,
    Integer price,
    Integer basePrice,
    Integer discountAmount,
    String ticketType,
    String pricingPolicyName,
    String promotionCode,
    Integer promotionDiscountAmount,
    String deliveryMethod,
    String deliveryMethodLabel,
    String deliveryMethodGuide) {}

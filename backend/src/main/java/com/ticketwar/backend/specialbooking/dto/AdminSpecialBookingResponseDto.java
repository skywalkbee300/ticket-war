package com.ticketwar.backend.specialbooking.dto;

import java.time.OffsetDateTime;

public record AdminSpecialBookingResponseDto(
    Long reservationId,
    String reservationStatus,
    Long paymentId,
    String paymentRequestId,
    String paymentStatus,
    String ticketNumber,
    String ticketStatus,
    Long gameId,
    Long seatId,
    Long userId,
    String channel,
    String audienceType,
    Integer priceSnapshot,
    Integer amount,
    String seatStatus,
    OffsetDateTime holdExpiresAt,
    OffsetDateTime confirmedAt,
    OffsetDateTime cancelledAt) {}

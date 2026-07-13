package com.ticketwar.reservationservice.reservation.dto;

import java.time.OffsetDateTime;

public record PaymentEntryReservationResponseDto(
    Long reservationId,
    Long userId,
    Long gameId,
    Long seatId,
    Integer priceSnapshot,
    String reservationStatus,
    String seatStatus,
    OffsetDateTime holdExpiresAt,
    String bookingChannel,
    String bookingAudienceType,
    String ticketType,
    String deliveryMethod,
    OffsetDateTime refundableUntil,
    boolean settlementClosed) {}

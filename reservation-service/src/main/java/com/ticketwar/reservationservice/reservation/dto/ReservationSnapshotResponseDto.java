package com.ticketwar.reservationservice.reservation.dto;

import java.time.OffsetDateTime;

public record ReservationSnapshotResponseDto(
    Long reservationId,
    Long userId,
    Long gameId,
    Long seatId,
    String status,
    String seatStatus,
    OffsetDateTime holdExpiresAt,
    OffsetDateTime confirmedAt,
    OffsetDateTime cancelledAt,
    String failureReason,
    String bookingChannel,
    String bookingAudienceType,
    Integer priceSnapshot,
    String ticketType,
    String deliveryMethod) {}

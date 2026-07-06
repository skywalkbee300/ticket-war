package com.ticketwar.reservationservice.reservation.repository;

import com.ticketwar.reservationservice.reservation.domain.ReservationStatus;
import java.time.OffsetDateTime;

public record ReservationRecord(
    Long reservationId,
    Long userId,
    Long gameId,
    Long seatId,
    ReservationStatus status,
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

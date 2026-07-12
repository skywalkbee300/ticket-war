package com.ticketwar.backend.integration.reservationservice;

import java.time.OffsetDateTime;

public record ExternalReservationSnapshotUpsertRequest(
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

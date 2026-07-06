package com.ticketwar.reservationservice.reservation.dto;

import java.time.OffsetDateTime;

public record ReservationDomainEventPayload(
    String eventId,
    String eventType,
    int eventVersion,
    OffsetDateTime occurredAt,
    Long reservationId,
    Long gameId,
    Long seatId,
    Long userId,
    String status,
    String bookingChannel,
    String reason,
    String actorType,
    String sourcePaymentRequestId,
    String dedupeKey,
    String traceId) {}

package com.ticketwar.ticketservice.ticket.dto;

import java.time.OffsetDateTime;

public record TicketDomainEventPayload(
    String eventId,
    String eventType,
    int eventVersion,
    OffsetDateTime occurredAt,
    Long ticketId,
    String ticketNumber,
    Long reservationId,
    Long paymentId,
    String paymentRequestId,
    Long gameId,
    Long seatId,
    Long userId,
    Long ownerUserId,
    String status,
    String bookingChannel,
    OffsetDateTime issuedAt,
    OffsetDateTime cancelledAt,
    String reason,
    Long actorId,
    String dedupeKey,
    String traceId) {}

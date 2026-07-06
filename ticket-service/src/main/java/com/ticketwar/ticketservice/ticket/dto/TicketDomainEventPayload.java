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
    Long gameId,
    Long seatId,
    Long userId,
    String status,
    String bookingChannel,
    String reason,
    Long actorId,
    String dedupeKey,
    String traceId) {}

package com.ticketwar.paymentservice.payment.dto;

import java.time.OffsetDateTime;

public record PaymentDomainEventPayload(
    String eventId,
    String eventType,
    Integer eventVersion,
    OffsetDateTime occurredAt,
    Long paymentId,
    String paymentRequestId,
    Long reservationId,
    Long gameId,
    Long seatId,
    Long userId,
    Integer amount,
    String paymentStatus,
    String bookingChannel,
    String reason,
    String actorType,
    Long actorId,
    String dedupeKey,
    String traceId) {}

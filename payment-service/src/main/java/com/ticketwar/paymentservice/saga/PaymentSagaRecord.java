package com.ticketwar.paymentservice.saga;

import java.time.OffsetDateTime;

public record PaymentSagaRecord(
    Long id,
    String paymentRequestId,
    Long reservationId,
    Long userId,
    Long gameId,
    Long seatId,
    String ticketNumber,
    PaymentSagaStatus status,
    String currentStep,
    String lastEventId,
    String lastEventType,
    String lastEventPayload,
    String failureService,
    String failureReason,
    int retryCount,
    int compensationCount,
    OffsetDateTime startedAt,
    OffsetDateTime updatedAt,
    OffsetDateTime completedAt,
    OffsetDateTime compensatedAt) {}

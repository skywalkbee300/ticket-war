package com.ticketwar.paymentservice.payment.repository;

import java.time.OffsetDateTime;

public record PaymentEntryCreateCommand(
    String paymentRequestId,
    String idempotencyKey,
    Long reservationId,
    Long gameId,
    Long seatId,
    Long userId,
    Integer amount,
    String bookingChannel,
    String bookingAudienceType,
    OffsetDateTime refundableUntil,
    boolean settlementClosed,
    OffsetDateTime requestedAt) {}

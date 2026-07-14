package com.ticketwar.backend.integration.paymentservice;

import java.time.OffsetDateTime;

public record ExternalPaymentSnapshotUpsertRequest(
    Long paymentId,
    String paymentRequestId,
    Long reservationId,
    Long gameId,
    Long seatId,
    Long userId,
    Integer amount,
    String status,
    String failReason,
    String providerCode,
    String providerTransactionId,
    String paymentMethodType,
    String paymentMethodLabel,
    String receiptNumber,
    Integer supplyAmount,
    Integer vatAmount,
    Boolean cashReceiptRequested,
    Boolean taxInvoiceRequested,
    String bookingChannel,
    String bookingAudienceType,
    OffsetDateTime refundableUntil,
    Boolean settlementClosed,
    OffsetDateTime requestedAt,
    OffsetDateTime respondedAt) {}

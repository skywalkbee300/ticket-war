package com.ticketwar.paymentservice.payment.dto;

import java.time.OffsetDateTime;

public record PaymentSnapshotResponseDto(
    String paymentRequestId,
    Long reservationId,
    Long gameId,
    Long seatId,
    Long userId,
    Integer amount,
    String status,
    String providerCode,
    String providerTransactionId,
    String paymentMethodType,
    String paymentMethodLabel,
    String receiptNumber,
    Integer supplyAmount,
    Integer vatAmount,
    Boolean cashReceiptRequested,
    Boolean taxInvoiceRequested,
    OffsetDateTime requestedAt,
    OffsetDateTime respondedAt) {}

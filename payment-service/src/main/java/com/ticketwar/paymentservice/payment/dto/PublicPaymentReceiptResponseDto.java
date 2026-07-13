package com.ticketwar.paymentservice.payment.dto;

import java.time.OffsetDateTime;

public record PublicPaymentReceiptResponseDto(
    String paymentRequestId,
    String paymentStatus,
    String receiptNumber,
    String providerCode,
    String providerTransactionId,
    String paymentMethodType,
    String paymentMethodLabel,
    Integer amount,
    Integer supplyAmount,
    Integer vatAmount,
    boolean cashReceiptRequested,
    boolean taxInvoiceRequested,
    Long gameId,
    Long reservationId,
    Long seatId,
    OffsetDateTime requestedAt,
    OffsetDateTime respondedAt) {}

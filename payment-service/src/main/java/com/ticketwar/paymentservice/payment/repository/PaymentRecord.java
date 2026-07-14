package com.ticketwar.paymentservice.payment.repository;

import com.ticketwar.paymentservice.payment.domain.PaymentStatus;
import java.time.OffsetDateTime;

public record PaymentRecord(
    Long paymentId,
    String paymentRequestId,
    Long reservationId,
    Long gameId,
    Long seatId,
    Long userId,
    Integer amount,
    PaymentStatus status,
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
    OffsetDateTime refundableUntil,
    Boolean settlementClosed,
    OffsetDateTime requestedAt,
    OffsetDateTime respondedAt) {}

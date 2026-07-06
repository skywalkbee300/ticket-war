package com.ticketwar.paymentservice.payment.repository;

import com.ticketwar.paymentservice.payment.domain.PaymentStatus;
import java.time.OffsetDateTime;

public record PaymentUpdateCommand(
    PaymentStatus status,
    String reason,
    String providerCode,
    String providerTransactionId,
    String paymentMethodType,
    String paymentMethodLabel,
    String receiptNumber,
    Integer supplyAmount,
    Integer vatAmount,
    Boolean cashReceiptRequested,
    Boolean taxInvoiceRequested,
    OffsetDateTime respondedAt) {}

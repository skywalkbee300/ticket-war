package com.ticketwar.paymentservice.payment.dto;

public record PublicCheckoutCompleteRequestDto(
    String checkoutToken,
    String outcome,
    String provider,
    String providerStatus,
    String providerTransactionId,
    String reason,
    String paymentMethodType,
    String paymentMethodLabel,
    String receiptNumber,
    Integer supplyAmount,
    Integer vatAmount,
    Boolean cashReceiptRequested,
    Boolean taxInvoiceRequested) {}

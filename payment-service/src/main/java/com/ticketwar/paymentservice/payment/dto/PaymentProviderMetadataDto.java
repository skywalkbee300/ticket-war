package com.ticketwar.paymentservice.payment.dto;

public record PaymentProviderMetadataDto(
    String providerCode,
    String providerTransactionId,
    String paymentMethodType,
    String paymentMethodLabel,
    String receiptNumber,
    Integer supplyAmount,
    Integer vatAmount,
    Boolean cashReceiptRequested,
    Boolean taxInvoiceRequested) {}

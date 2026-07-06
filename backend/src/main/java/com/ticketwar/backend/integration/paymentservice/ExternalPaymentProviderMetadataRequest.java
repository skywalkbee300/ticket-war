package com.ticketwar.backend.integration.paymentservice;

public record ExternalPaymentProviderMetadataRequest(
    String providerCode,
    String providerTransactionId,
    String paymentMethodType,
    String paymentMethodLabel,
    String receiptNumber,
    Integer supplyAmount,
    Integer vatAmount,
    Boolean cashReceiptRequested,
    Boolean taxInvoiceRequested) {}

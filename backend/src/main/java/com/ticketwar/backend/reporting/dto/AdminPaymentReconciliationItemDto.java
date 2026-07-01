package com.ticketwar.backend.reporting.dto;

public record AdminPaymentReconciliationItemDto(
    String paymentRequestId,
    String providerTransactionId,
    String result,
    String internalStatus,
    String providerStatus,
    Integer internalAmount,
    Integer providerAmount,
    String message) {}

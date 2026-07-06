package com.ticketwar.reportingservice.reporting.dto;

public record AdminPaymentReconciliationItemDto(
    String paymentRequestId,
    String providerTransactionId,
    String result,
    String internalStatus,
    String providerStatus,
    Integer internalAmount,
    Integer providerAmount,
    String internalPaymentMethodType,
    String providerPaymentMethodType,
    String message) {

  public AdminPaymentReconciliationItemDto(
      String paymentRequestId,
      String providerTransactionId,
      String result,
      String internalStatus,
      String providerStatus,
      Integer internalAmount,
      Integer providerAmount,
      String message) {
    this(
        paymentRequestId,
        providerTransactionId,
        result,
        internalStatus,
        providerStatus,
        internalAmount,
        providerAmount,
        null,
        null,
        message);
  }
}

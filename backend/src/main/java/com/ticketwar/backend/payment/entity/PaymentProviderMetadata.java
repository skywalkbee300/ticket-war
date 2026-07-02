package com.ticketwar.backend.payment.entity;

public record PaymentProviderMetadata(
    String providerCode,
    String providerTransactionId,
    PaymentMethodType paymentMethodType,
    String paymentMethodLabel,
    String receiptNumber,
    Integer supplyAmount,
    Integer vatAmount,
    Boolean cashReceiptRequested,
    Boolean taxInvoiceRequested) {

  public static PaymentProviderMetadata empty() {
    return new PaymentProviderMetadata(null, null, null, null, null, null, null, false, false);
  }

  public static PaymentProviderMetadata fromCheckout(
      String providerCode,
      String providerTransactionId,
      String paymentMethodType,
      String paymentMethodLabel,
      String receiptNumber,
      Integer supplyAmount,
      Integer vatAmount,
      Boolean cashReceiptRequested,
      Boolean taxInvoiceRequested) {
    return new PaymentProviderMetadata(
        providerCode,
        providerTransactionId,
        paymentMethodType == null || paymentMethodType.isBlank()
            ? null
            : PaymentMethodType.from(paymentMethodType),
        paymentMethodLabel,
        receiptNumber,
        supplyAmount,
        vatAmount,
        cashReceiptRequested,
        taxInvoiceRequested);
  }

  public boolean hasProviderPayload() {
    return hasText(providerCode)
        || hasText(providerTransactionId)
        || paymentMethodType != null
        || hasText(paymentMethodLabel)
        || hasText(receiptNumber)
        || supplyAmount != null
        || vatAmount != null
        || cashReceiptRequested != null
        || taxInvoiceRequested != null;
  }

  private static boolean hasText(String value) {
    return value != null && !value.isBlank();
  }
}

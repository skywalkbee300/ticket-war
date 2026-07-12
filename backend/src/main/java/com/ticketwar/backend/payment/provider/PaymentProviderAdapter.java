package com.ticketwar.backend.payment.provider;

import com.ticketwar.backend.payment.config.PaymentCheckoutProperties;
import com.ticketwar.backend.payment.dto.PaymentCheckoutOutcome;

public interface PaymentProviderAdapter {

  String providerCode();

  default boolean acceptsClientResult() {
    return false;
  }

  String buildCheckoutUrl(
      PaymentCheckoutProperties properties,
      String checkoutToken,
      Long gameId,
      String provider,
      String paymentMethodType,
      String paymentMethodLabel);

  PaymentCheckoutOutcome resolveOutcome(String outcome, String providerStatus);

  String normalizeReason(
      PaymentCheckoutOutcome outcome, String reason, String providerTransactionId);
}

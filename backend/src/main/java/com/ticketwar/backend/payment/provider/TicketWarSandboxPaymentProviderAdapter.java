package com.ticketwar.backend.payment.provider;

import com.ticketwar.backend.global.exception.BusinessException;
import com.ticketwar.backend.payment.config.PaymentCheckoutProperties;
import com.ticketwar.backend.payment.dto.PaymentCheckoutOutcome;
import com.ticketwar.backend.payment.exception.PaymentErrorCode;
import java.util.Locale;
import java.util.Set;
import org.springframework.stereotype.Component;
import org.springframework.web.util.UriComponentsBuilder;

@Component
public class TicketWarSandboxPaymentProviderAdapter implements PaymentProviderAdapter {

  private static final Set<String> SUCCESS_STATUSES =
      Set.of("SUCCESS", "SUCCEEDED", "PAID", "APPROVED");
  private static final Set<String> FAIL_STATUSES = Set.of("FAIL", "FAILED", "DECLINED", "ERROR");
  private static final Set<String> CANCEL_STATUSES =
      Set.of("CANCEL", "CANCELLED", "CANCELED", "ABORTED");

  @Override
  public String providerCode() {
    return "TICKET_WAR_SANDBOX";
  }

  @Override
  public boolean acceptsClientResult() {
    return true;
  }

  @Override
  public String buildCheckoutUrl(
      PaymentCheckoutProperties properties,
      String checkoutToken,
      Long gameId,
      String provider,
      String paymentMethodType,
      String paymentMethodLabel) {
    UriComponentsBuilder builder =
        UriComponentsBuilder.fromUriString(properties.getFrontendBaseUrl())
            .path(properties.getSandboxPath())
            .queryParam("token", checkoutToken)
            .queryParam("gameId", gameId)
            .queryParam("provider", provider);
    if (paymentMethodType != null && !paymentMethodType.isBlank()) {
      builder.queryParam("method", paymentMethodType);
    }
    if (paymentMethodLabel != null && !paymentMethodLabel.isBlank()) {
      builder.queryParam("methodLabel", paymentMethodLabel);
    }
    return builder.toUriString();
  }

  @Override
  public PaymentCheckoutOutcome resolveOutcome(String outcome, String providerStatus) {
    if (outcome != null && !outcome.isBlank()) {
      return PaymentCheckoutOutcome.from(outcome);
    }

    String normalizedStatus = normalize(providerStatus);
    if (normalizedStatus.isBlank()) {
      throw new BusinessException(PaymentErrorCode.PAYMENT_CHECKOUT_INVALID_REQUEST);
    }
    if (SUCCESS_STATUSES.contains(normalizedStatus)) {
      return PaymentCheckoutOutcome.SUCCESS;
    }
    if (FAIL_STATUSES.contains(normalizedStatus)) {
      return PaymentCheckoutOutcome.FAIL;
    }
    if (CANCEL_STATUSES.contains(normalizedStatus)) {
      return PaymentCheckoutOutcome.CANCEL;
    }
    throw new BusinessException(PaymentErrorCode.PAYMENT_CHECKOUT_INVALID_REQUEST);
  }

  @Override
  public String normalizeReason(
      PaymentCheckoutOutcome outcome, String reason, String providerTransactionId) {
    if (reason != null && !reason.isBlank()) {
      return reason.trim();
    }
    if (outcome == PaymentCheckoutOutcome.SUCCESS) {
      return null;
    }

    String txSuffix =
        providerTransactionId != null && !providerTransactionId.isBlank()
            ? " tx=" + providerTransactionId.trim()
            : "";
    return switch (outcome) {
      case FAIL -> "TICKET_WAR_SANDBOX callback failed" + txSuffix;
      case CANCEL -> "TICKET_WAR_SANDBOX callback cancelled" + txSuffix;
      case SUCCESS -> null;
    };
  }

  private String normalize(String value) {
    return value == null ? "" : value.trim().toUpperCase(Locale.ROOT);
  }
}

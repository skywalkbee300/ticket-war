package com.ticketwar.backend.payment.provider;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.ticketwar.backend.global.exception.BusinessException;
import com.ticketwar.backend.payment.config.PaymentCheckoutProperties;
import com.ticketwar.backend.payment.dto.PaymentCheckoutOutcome;
import com.ticketwar.backend.payment.exception.PaymentErrorCode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class TicketWarSandboxPaymentProviderAdapterTest {

  private TicketWarSandboxPaymentProviderAdapter adapter;
  private PaymentCheckoutProperties properties;

  @BeforeEach
  void setUp() {
    adapter = new TicketWarSandboxPaymentProviderAdapter();
    properties = new PaymentCheckoutProperties();
  }

  @Test
  void buildCheckoutUrl_shouldIncludeProviderAndToken() {
    String url =
        adapter.buildCheckoutUrl(
            properties, "checkout-token", 10L, "TICKET_WAR_SANDBOX", "EASY_PAY", "간편결제");

    assertEquals(
        "http://localhost:5173/payments/checkout/sandbox?token=checkout-token&gameId=10&provider=TICKET_WAR_SANDBOX&method=EASY_PAY&methodLabel=%EA%B0%84%ED%8E%B8%EA%B2%B0%EC%A0%9C",
        url);
  }

  @Test
  void resolveOutcome_shouldUseProviderStatus_whenOutcomeMissing() {
    assertEquals(PaymentCheckoutOutcome.SUCCESS, adapter.resolveOutcome(null, "PAID"));
    assertEquals(PaymentCheckoutOutcome.FAIL, adapter.resolveOutcome("", "FAILED"));
    assertEquals(PaymentCheckoutOutcome.CANCEL, adapter.resolveOutcome("  ", "canceled"));
  }

  @Test
  void resolveOutcome_shouldThrow_whenOutcomeAndStatusInvalid() {
    BusinessException exception =
        assertThrows(BusinessException.class, () -> adapter.resolveOutcome(null, "UNKNOWN_STATUS"));

    assertEquals(PaymentErrorCode.PAYMENT_CHECKOUT_INVALID_REQUEST, exception.getErrorCode());
  }

  @Test
  void normalizeReason_shouldReturnExpectedFallback() {
    assertNull(adapter.normalizeReason(PaymentCheckoutOutcome.SUCCESS, null, "tx1"));
    assertEquals(
        "TICKET_WAR_SANDBOX callback failed tx=tx_fail",
        adapter.normalizeReason(PaymentCheckoutOutcome.FAIL, null, "tx_fail"));
    assertEquals(
        "사용자 취소", adapter.normalizeReason(PaymentCheckoutOutcome.CANCEL, "사용자 취소", "tx_cancel"));
  }
}

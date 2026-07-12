package com.ticketwar.backend.payment.service;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.ticketwar.backend.global.exception.BusinessException;
import com.ticketwar.backend.payment.config.PaymentCheckoutProperties;
import com.ticketwar.backend.payment.exception.PaymentErrorCode;
import org.junit.jupiter.api.Test;

class PaymentClientResultGuardTest {

  @Test
  void requireSandboxProvider_shouldAllowSandbox() {
    PaymentCheckoutProperties properties = new PaymentCheckoutProperties();
    properties.setProvider("TICKET_WAR_SANDBOX");

    assertDoesNotThrow(() -> new PaymentClientResultGuard(properties).requireSandboxProvider());
  }

  @Test
  void requireSandboxProvider_shouldRejectLiveProvider() {
    PaymentCheckoutProperties properties = new PaymentCheckoutProperties();
    properties.setProvider("TICKET_WAR_LIVE");

    BusinessException exception =
        assertThrows(
            BusinessException.class,
            () -> new PaymentClientResultGuard(properties).requireSandboxProvider());

    assertEquals(PaymentErrorCode.PAYMENT_PROVIDER_CONFIRMATION_REQUIRED, exception.getErrorCode());
  }
}

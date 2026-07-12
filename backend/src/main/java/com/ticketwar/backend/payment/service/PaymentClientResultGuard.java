package com.ticketwar.backend.payment.service;

import com.ticketwar.backend.global.exception.BusinessException;
import com.ticketwar.backend.payment.config.PaymentCheckoutProperties;
import com.ticketwar.backend.payment.exception.PaymentErrorCode;
import org.springframework.stereotype.Component;

@Component
public class PaymentClientResultGuard {

  private final PaymentCheckoutProperties checkoutProperties;

  public PaymentClientResultGuard(PaymentCheckoutProperties checkoutProperties) {
    this.checkoutProperties = checkoutProperties;
  }

  public void requireSandboxProvider() {
    if (!"TICKET_WAR_SANDBOX".equalsIgnoreCase(checkoutProperties.getProvider())) {
      throw new BusinessException(PaymentErrorCode.PAYMENT_PROVIDER_CONFIRMATION_REQUIRED);
    }
  }
}

package com.ticketwar.backend.payment.dto;

import com.ticketwar.backend.global.exception.BusinessException;
import com.ticketwar.backend.payment.exception.PaymentErrorCode;

public enum PaymentCheckoutOutcome {
  SUCCESS,
  FAIL,
  CANCEL;

  public static PaymentCheckoutOutcome from(String value) {
    if (value == null || value.isBlank()) {
      throw new BusinessException(PaymentErrorCode.PAYMENT_CHECKOUT_INVALID_REQUEST);
    }
    try {
      return PaymentCheckoutOutcome.valueOf(value.trim().toUpperCase());
    } catch (IllegalArgumentException exception) {
      throw new BusinessException(PaymentErrorCode.PAYMENT_CHECKOUT_INVALID_REQUEST);
    }
  }
}

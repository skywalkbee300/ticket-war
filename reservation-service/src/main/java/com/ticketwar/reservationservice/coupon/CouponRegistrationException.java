package com.ticketwar.reservationservice.coupon;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

public class CouponRegistrationException extends ResponseStatusException {
  private final String code;
  private final String userMessage;

  public CouponRegistrationException(
      HttpStatus status, String code, String reason, String userMessage) {
    super(status, reason);
    this.code = code;
    this.userMessage = userMessage;
  }

  public String code() {
    return code;
  }

  public String userMessage() {
    return userMessage;
  }
}

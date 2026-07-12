package com.ticketwar.backend.payment.exception;

import com.ticketwar.backend.global.exception.ErrorCode;
import org.springframework.http.HttpStatus;

public enum PaymentErrorCode implements ErrorCode {
  PAYMENT_NOT_FOUND("PAYMENT_NOT_FOUND", HttpStatus.NOT_FOUND, "결제 요청을 찾을 수 없습니다."),
  PAYMENT_NOT_OWNED("PAYMENT_NOT_OWNED", HttpStatus.FORBIDDEN, "본인의 결제 요청만 처리할 수 있습니다."),
  PAYMENT_ALREADY_FINALIZED("PAYMENT_ALREADY_FINALIZED", HttpStatus.CONFLICT, "이미 완료된 결제 요청입니다."),
  PAYMENT_REFUND_DEADLINE_PASSED(
      "PAYMENT_REFUND_DEADLINE_PASSED", HttpStatus.CONFLICT, "환불 가능 시간을 지나 취소할 수 없습니다."),
  PAYMENT_HOLD_EXPIRED("PAYMENT_HOLD_EXPIRED", HttpStatus.CONFLICT, "Hold가 만료되어 결제를 진행할 수 없습니다."),
  PAYMENT_INVALID_STATE("PAYMENT_INVALID_STATE", HttpStatus.CONFLICT, "현재 결제 상태에서는 처리할 수 없습니다."),
  PAYMENT_WEBHOOK_DISABLED(
      "PAYMENT_WEBHOOK_DISABLED", HttpStatus.SERVICE_UNAVAILABLE, "결제 웹훅 처리가 비활성화되어 있습니다."),
  PAYMENT_WEBHOOK_INVALID_SIGNATURE(
      "PAYMENT_WEBHOOK_INVALID_SIGNATURE", HttpStatus.UNAUTHORIZED, "웹훅 서명이 유효하지 않습니다."),
  PAYMENT_WEBHOOK_INVALID_TIMESTAMP(
      "PAYMENT_WEBHOOK_INVALID_TIMESTAMP", HttpStatus.UNAUTHORIZED, "웹훅 타임스탬프가 유효하지 않습니다."),
  PAYMENT_WEBHOOK_INVALID_EVENT(
      "PAYMENT_WEBHOOK_INVALID_EVENT", HttpStatus.BAD_REQUEST, "유효하지 않은 웹훅 이벤트입니다."),
  PAYMENT_CHECKOUT_INVALID_REQUEST(
      "PAYMENT_CHECKOUT_INVALID_REQUEST", HttpStatus.BAD_REQUEST, "유효하지 않은 결제창 요청입니다."),
  PAYMENT_CHECKOUT_TOKEN_INVALID(
      "PAYMENT_CHECKOUT_TOKEN_INVALID", HttpStatus.UNAUTHORIZED, "결제창 세션 토큰이 유효하지 않습니다."),
  PAYMENT_CHECKOUT_TOKEN_EXPIRED(
      "PAYMENT_CHECKOUT_TOKEN_EXPIRED", HttpStatus.UNAUTHORIZED, "결제창 세션 토큰이 만료되었습니다."),
  PAYMENT_CHECKOUT_TOKEN_REUSED(
      "PAYMENT_CHECKOUT_TOKEN_REUSED", HttpStatus.CONFLICT, "이미 사용된 결제창 세션입니다."),
  PAYMENT_PROVIDER_NOT_SUPPORTED(
      "PAYMENT_PROVIDER_NOT_SUPPORTED", HttpStatus.BAD_REQUEST, "지원하지 않는 결제 제공자입니다."),
  PAYMENT_PROVIDER_CONFIRMATION_REQUIRED(
      "PAYMENT_PROVIDER_CONFIRMATION_REQUIRED", HttpStatus.CONFLICT, "운영 결제 결과는 PG 웹훅 확인 후 반영됩니다.");

  private final String code;
  private final HttpStatus httpStatus;
  private final String message;

  PaymentErrorCode(String code, HttpStatus httpStatus, String message) {
    this.code = code;
    this.httpStatus = httpStatus;
    this.message = message;
  }

  @Override
  public String getCode() {
    return code;
  }

  @Override
  public HttpStatus getHttpStatus() {
    return httpStatus;
  }

  @Override
  public String getMessage() {
    return message;
  }
}

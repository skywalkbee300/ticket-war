package com.ticketwar.backend.pricing.exception;

import com.ticketwar.backend.global.exception.ErrorCode;
import org.springframework.http.HttpStatus;

public enum PricingErrorCode implements ErrorCode {
  PROMOTION_CODE_NOT_FOUND(
      "PRICING_PROMOTION_CODE_NOT_FOUND", HttpStatus.NOT_FOUND, "프로모션 코드를 찾을 수 없습니다."),
  PROMOTION_CODE_NOT_ACTIVE(
      "PRICING_PROMOTION_CODE_NOT_ACTIVE", HttpStatus.CONFLICT, "현재 사용할 수 없는 프로모션 코드입니다."),
  PROMOTION_CODE_SCOPE_MISMATCH(
      "PRICING_PROMOTION_CODE_SCOPE_MISMATCH",
      HttpStatus.CONFLICT,
      "이 좌석/권종/예매 채널에는 사용할 수 없는 프로모션 코드입니다."),
  PROMOTION_CODE_ALREADY_USED(
      "PRICING_PROMOTION_CODE_ALREADY_USED", HttpStatus.CONFLICT, "이미 사용 중이거나 사용 완료된 프로모션 코드입니다."),
  PROMOTION_CODE_ALREADY_EXISTS(
      "PRICING_PROMOTION_CODE_ALREADY_EXISTS", HttpStatus.CONFLICT, "이미 등록된 프로모션 코드입니다.");

  private final String code;
  private final HttpStatus httpStatus;
  private final String message;

  PricingErrorCode(String code, HttpStatus httpStatus, String message) {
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

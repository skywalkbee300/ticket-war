package com.ticketwar.backend.resale.exception;

import com.ticketwar.backend.global.exception.ErrorCode;
import org.springframework.http.HttpStatus;

public enum ResaleErrorCode implements ErrorCode {
  RESALE_WAITLIST_ALREADY_EXISTS(
      "RESALE_WAITLIST_ALREADY_EXISTS", HttpStatus.CONFLICT, "이미 등록된 취소표 대기가 있습니다."),
  RESALE_WAITLIST_NOT_FOUND(
      "RESALE_WAITLIST_NOT_FOUND", HttpStatus.NOT_FOUND, "취소표 대기를 찾을 수 없습니다."),
  RESALE_WAITLIST_NOT_CANCELLABLE(
      "RESALE_WAITLIST_NOT_CANCELLABLE", HttpStatus.CONFLICT, "취소할 수 없는 취소표 대기 상태입니다."),
  RESALE_OFFER_NOT_FOUND("RESALE_OFFER_NOT_FOUND", HttpStatus.NOT_FOUND, "취소표 offer를 찾을 수 없습니다."),
  RESALE_OFFER_NOT_OWNED(
      "RESALE_OFFER_NOT_OWNED", HttpStatus.FORBIDDEN, "본인의 취소표 offer만 처리할 수 있습니다."),
  RESALE_OFFER_INVALID_STATE(
      "RESALE_OFFER_INVALID_STATE", HttpStatus.CONFLICT, "현재 취소표 offer 상태에서는 처리할 수 없습니다."),
  RESALE_OFFER_EXPIRED("RESALE_OFFER_EXPIRED", HttpStatus.CONFLICT, "취소표 offer가 만료되었습니다."),
  RESALE_SEAT_NOT_AVAILABLE(
      "RESALE_SEAT_NOT_AVAILABLE", HttpStatus.CONFLICT, "취소표 offer 좌석을 처리할 수 없습니다.");

  private final String code;
  private final HttpStatus httpStatus;
  private final String message;

  ResaleErrorCode(String code, HttpStatus httpStatus, String message) {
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

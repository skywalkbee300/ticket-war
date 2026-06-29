package com.ticketwar.backend.specialbooking.exception;

import com.ticketwar.backend.global.exception.ErrorCode;
import org.springframework.http.HttpStatus;

public enum SpecialBookingErrorCode implements ErrorCode {
  SPECIAL_BOOKING_CHANNEL_NOT_ALLOWED(
      "SPECIAL_BOOKING_CHANNEL_NOT_ALLOWED", HttpStatus.BAD_REQUEST, "지원하지 않는 특수 예매 채널입니다."),
  SPECIAL_BOOKING_SEAT_ALREADY_ASSIGNED(
      "SPECIAL_BOOKING_SEAT_ALREADY_ASSIGNED", HttpStatus.CONFLICT, "이미 배정되었거나 점유 중인 좌석입니다."),
  SPECIAL_BOOKING_GAME_NOT_AVAILABLE(
      "SPECIAL_BOOKING_GAME_NOT_AVAILABLE", HttpStatus.CONFLICT, "현재 특수/현장 예매를 처리할 수 없는 경기입니다."),
  SPECIAL_BOOKING_NOT_FOUND("SPECIAL_BOOKING_NOT_FOUND", HttpStatus.NOT_FOUND, "특수 예매를 찾을 수 없습니다."),
  SPECIAL_BOOKING_INVALID_STATE(
      "SPECIAL_BOOKING_INVALID_STATE", HttpStatus.CONFLICT, "현재 상태에서는 특수 예매를 처리할 수 없습니다.");

  private final String code;
  private final HttpStatus httpStatus;
  private final String message;

  SpecialBookingErrorCode(String code, HttpStatus httpStatus, String message) {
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

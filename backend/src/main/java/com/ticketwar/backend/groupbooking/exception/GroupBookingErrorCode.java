package com.ticketwar.backend.groupbooking.exception;

import com.ticketwar.backend.global.exception.ErrorCode;
import org.springframework.http.HttpStatus;

public enum GroupBookingErrorCode implements ErrorCode {
  GROUP_BOOKING_NOT_FOUND("GROUP_BOOKING_NOT_FOUND", HttpStatus.NOT_FOUND, "단체 관람 신청을 찾을 수 없습니다."),
  GROUP_BOOKING_INVALID_STATE(
      "GROUP_BOOKING_INVALID_STATE", HttpStatus.CONFLICT, "현재 상태에서는 단체 관람 신청을 처리할 수 없습니다."),
  GROUP_BOOKING_GAME_NOT_AVAILABLE(
      "GROUP_BOOKING_GAME_NOT_AVAILABLE", HttpStatus.CONFLICT, "현재 단체 관람 신청/배정을 처리할 수 없는 경기입니다."),
  GROUP_BOOKING_SEAT_COUNT_MISMATCH(
      "GROUP_BOOKING_SEAT_COUNT_MISMATCH", HttpStatus.BAD_REQUEST, "배정 좌석 수가 신청 좌석 수와 일치하지 않습니다."),
  GROUP_BOOKING_SEAT_NOT_AVAILABLE(
      "GROUP_BOOKING_SEAT_NOT_AVAILABLE", HttpStatus.CONFLICT, "단체 관람에 배정할 수 없는 좌석입니다.");

  private final String code;
  private final HttpStatus httpStatus;
  private final String message;

  GroupBookingErrorCode(String code, HttpStatus httpStatus, String message) {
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

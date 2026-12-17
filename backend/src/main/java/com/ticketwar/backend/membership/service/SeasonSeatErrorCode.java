package com.ticketwar.backend.membership.service;

import com.ticketwar.backend.global.exception.ErrorCode;
import org.springframework.http.HttpStatus;

public enum SeasonSeatErrorCode implements ErrorCode {
  MEMBERSHIP_REQUIRED(
      "SEASON_SEAT_MEMBERSHIP_REQUIRED", HttpStatus.FORBIDDEN, "해당 구단의 시즌권 가입이 필요합니다."),
  INVALID_SEAT("SEASON_SEAT_INVALID", HttpStatus.BAD_REQUEST, "해당 구단·시즌의 홈경기 좌석을 선택해 주세요."),
  CONFLICT(
      "SEASON_SEAT_CONFLICT",
      HttpStatus.CONFLICT,
      "이미 배정되었거나 대상 홈경기에 예매·선점된 좌석입니다. 다른 좌석을 선택하거나 기존 고정 좌석을 확인해 주세요.");
  private final String code;
  private final HttpStatus httpStatus;
  private final String message;

  SeasonSeatErrorCode(String code, HttpStatus httpStatus, String message) {
    this.code = code;
    this.httpStatus = httpStatus;
    this.message = message;
  }

  public String getCode() {
    return code;
  }

  public HttpStatus getHttpStatus() {
    return httpStatus;
  }

  public String getMessage() {
    return message;
  }
}

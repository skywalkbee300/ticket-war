package com.ticketwar.backend.game.exception;

import com.ticketwar.backend.global.exception.ErrorCode;
import org.springframework.http.HttpStatus;

public enum GameErrorCode implements ErrorCode {
  GAME_NOT_FOUND("GAME_NOT_FOUND", HttpStatus.NOT_FOUND, "요청한 경기를 찾을 수 없습니다."),
  SEAT_NOT_FOUND("SEAT_NOT_FOUND", HttpStatus.NOT_FOUND, "요청한 좌석을 찾을 수 없습니다.");

  private final String code;
  private final HttpStatus httpStatus;
  private final String message;

  GameErrorCode(String code, HttpStatus httpStatus, String message) {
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

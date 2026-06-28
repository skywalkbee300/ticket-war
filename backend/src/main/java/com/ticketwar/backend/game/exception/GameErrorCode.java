package com.ticketwar.backend.game.exception;

import com.ticketwar.backend.global.exception.ErrorCode;
import org.springframework.http.HttpStatus;

public enum GameErrorCode implements ErrorCode {
  GAME_NOT_FOUND("GAME_NOT_FOUND", HttpStatus.NOT_FOUND, "요청한 경기를 찾을 수 없습니다."),
  SEAT_NOT_FOUND("SEAT_NOT_FOUND", HttpStatus.NOT_FOUND, "요청한 좌석을 찾을 수 없습니다."),
  STADIUM_SEAT_TEMPLATE_NOT_FOUND(
      "STADIUM_SEAT_TEMPLATE_NOT_FOUND", HttpStatus.NOT_FOUND, "요청한 좌석 템플릿을 찾을 수 없습니다."),
  STADIUM_SEAT_TEMPLATE_INVALID_RULE(
      "STADIUM_SEAT_TEMPLATE_INVALID_RULE", HttpStatus.BAD_REQUEST, "좌석 템플릿 규칙이 올바르지 않습니다."),
  STADIUM_SEAT_TEMPLATE_INACTIVE(
      "STADIUM_SEAT_TEMPLATE_INACTIVE", HttpStatus.BAD_REQUEST, "비활성 좌석 템플릿은 적용할 수 없습니다."),
  GAME_SEATS_ALREADY_EXISTS(
      "GAME_SEATS_ALREADY_EXISTS", HttpStatus.CONFLICT, "이미 좌석이 존재하는 경기는 템플릿으로 좌석을 생성할 수 없습니다."),
  GAME_SEAT_TEMPLATE_GENERATION_BLOCKED(
      "GAME_SEAT_TEMPLATE_GENERATION_BLOCKED",
      HttpStatus.CONFLICT,
      "예약 또는 결제 이력이 있는 경기는 좌석 생성을 변경할 수 없습니다.");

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

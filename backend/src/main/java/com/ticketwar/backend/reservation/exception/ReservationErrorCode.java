package com.ticketwar.backend.reservation.exception;

import com.ticketwar.backend.global.exception.ErrorCode;
import org.springframework.http.HttpStatus;

public enum ReservationErrorCode implements ErrorCode {
  RESERVATION_NOT_FOUND("RESERVATION_NOT_FOUND", HttpStatus.NOT_FOUND, "예약을 찾을 수 없습니다."),
  RESERVATION_NOT_OWNED("RESERVATION_NOT_OWNED", HttpStatus.FORBIDDEN, "본인 예약만 해제할 수 있습니다."),
  RESERVATION_NOT_CANCELLABLE(
      "RESERVATION_NOT_CANCELLABLE", HttpStatus.CONFLICT, "현재 해제할 수 없는 예약 상태입니다."),
  RESERVATION_BOOKING_NOT_OPEN(
      "RESERVATION_BOOKING_NOT_OPEN", HttpStatus.CONFLICT, "아직 예매 오픈 시간이 아닙니다."),
  RESERVATION_BOOKING_CLOSED(
      "RESERVATION_BOOKING_CLOSED", HttpStatus.CONFLICT, "예매 마감 시간이 지나 요청을 처리할 수 없습니다."),
  RESERVATION_PURCHASE_LIMIT_EXCEEDED(
      "RESERVATION_PURCHASE_LIMIT_EXCEEDED", HttpStatus.CONFLICT, "해당 경기의 최대 예매 가능 수량을 초과했습니다."),
  RESERVATION_CANCELLATION_DEADLINE_PASSED(
      "RESERVATION_CANCELLATION_DEADLINE_PASSED",
      HttpStatus.CONFLICT,
      "취소 가능 시간을 지나 예약을 해제할 수 없습니다."),
  RESERVATION_INVALID_STATE_TRANSITION(
      "RESERVATION_INVALID_STATE_TRANSITION", HttpStatus.CONFLICT, "허용되지 않은 예약 상태 전이입니다."),
  RESERVATION_PRICE_CHANGED(
      "RESERVATION_PRICE_CHANGED", HttpStatus.CONFLICT, "좌석 가격이 변경되었습니다. 다시 확인해 주세요."),

  SEAT_NOT_FOUND("RESERVATION_SEAT_NOT_FOUND", HttpStatus.NOT_FOUND, "좌석을 찾을 수 없습니다."),
  SEAT_GAME_MISMATCH(
      "RESERVATION_SEAT_GAME_MISMATCH", HttpStatus.BAD_REQUEST, "선택한 좌석이 해당 경기에 속하지 않습니다."),
  SEAT_ALREADY_HELD("RESERVATION_SEAT_ALREADY_HELD", HttpStatus.CONFLICT, "이미 다른 사용자가 선점한 좌석입니다."),
  SEAT_ALREADY_BOOKED("RESERVATION_SEAT_ALREADY_BOOKED", HttpStatus.CONFLICT, "이미 예약 확정된 좌석입니다."),
  HOLD_LIMIT_EXCEEDED(
      "RESERVATION_HOLD_LIMIT_EXCEEDED", HttpStatus.CONFLICT, "선점 가능한 좌석 수를 초과했습니다."),
  SEAT_NOT_HOLDABLE("RESERVATION_SEAT_NOT_HOLDABLE", HttpStatus.CONFLICT, "현재 선점할 수 없는 좌석 상태입니다."),
  HOLD_CONCURRENCY_GUARD_UNAVAILABLE(
      "RESERVATION_HOLD_CONCURRENCY_GUARD_UNAVAILABLE",
      HttpStatus.SERVICE_UNAVAILABLE,
      "좌석 선점 보호 시스템이 일시적으로 사용할 수 없습니다. 잠시 후 다시 시도해 주세요.");

  private final String code;
  private final HttpStatus httpStatus;
  private final String message;

  ReservationErrorCode(String code, HttpStatus httpStatus, String message) {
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

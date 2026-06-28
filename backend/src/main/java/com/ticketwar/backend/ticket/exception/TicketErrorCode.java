package com.ticketwar.backend.ticket.exception;

import com.ticketwar.backend.global.exception.ErrorCode;
import org.springframework.http.HttpStatus;

public enum TicketErrorCode implements ErrorCode {
  TICKET_NOT_FOUND("TICKET_NOT_FOUND", HttpStatus.NOT_FOUND, "티켓을 찾을 수 없습니다."),
  TICKET_NOT_OWNED("TICKET_NOT_OWNED", HttpStatus.FORBIDDEN, "본인 티켓만 조회할 수 있습니다."),
  TICKET_QR_INVALID("TICKET_QR_INVALID", HttpStatus.BAD_REQUEST, "유효하지 않은 QR 토큰입니다."),
  TICKET_ALREADY_CHECKED_IN("TICKET_ALREADY_CHECKED_IN", HttpStatus.CONFLICT, "이미 검표 완료된 티켓입니다."),
  TICKET_CANCELLED("TICKET_CANCELLED", HttpStatus.CONFLICT, "취소된 티켓은 사용할 수 없습니다."),
  TICKET_NOT_GIFTABLE("TICKET_NOT_GIFTABLE", HttpStatus.CONFLICT, "현재 상태에서는 선물할 수 없는 티켓입니다."),
  TICKET_GIFT_ALREADY_PENDING(
      "TICKET_GIFT_ALREADY_PENDING", HttpStatus.CONFLICT, "이미 처리 대기 중인 선물 요청이 있습니다."),
  TICKET_GIFT_NOT_PENDING("TICKET_GIFT_NOT_PENDING", HttpStatus.CONFLICT, "처리할 수 있는 선물 요청이 없습니다."),
  TICKET_GIFT_RECIPIENT_ONLY(
      "TICKET_GIFT_RECIPIENT_ONLY", HttpStatus.FORBIDDEN, "선물 받는 사용자만 처리할 수 있습니다."),
  TICKET_GIFT_SENDER_ONLY(
      "TICKET_GIFT_SENDER_ONLY", HttpStatus.FORBIDDEN, "선물 보낸 사용자만 처리할 수 있습니다."),
  TICKET_GIFT_EXPIRED("TICKET_GIFT_EXPIRED", HttpStatus.CONFLICT, "선물 요청이 만료되었습니다."),
  TICKET_GIFT_RECIPIENT_NOT_FOUND(
      "TICKET_GIFT_RECIPIENT_NOT_FOUND", HttpStatus.NOT_FOUND, "선물 받을 사용자를 찾을 수 없습니다."),
  TICKET_GIFT_SELF_NOT_ALLOWED(
      "TICKET_GIFT_SELF_NOT_ALLOWED", HttpStatus.BAD_REQUEST, "본인에게는 티켓을 선물할 수 없습니다."),
  TICKET_PAYMENT_NOT_CONFIRMED(
      "TICKET_PAYMENT_NOT_CONFIRMED", HttpStatus.CONFLICT, "결제가 완료된 티켓만 발권할 수 있습니다.");

  private final String code;
  private final HttpStatus httpStatus;
  private final String message;

  TicketErrorCode(String code, HttpStatus httpStatus, String message) {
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

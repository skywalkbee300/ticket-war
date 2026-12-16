package com.ticketwar.backend.traffic.exception;

import com.ticketwar.backend.global.exception.ErrorCode;
import org.springframework.http.HttpStatus;

public enum TrafficErrorCode implements ErrorCode {
  QUEUE_UNAVAILABLE(
      "QUEUE_UNAVAILABLE",
      HttpStatus.SERVICE_UNAVAILABLE,
      "대기열에 일시적으로 연결할 수 없습니다. 잠시 후 다시 시도해 주세요."),
  QUEUE_REQUIRED("QUEUE_REQUIRED", HttpStatus.TOO_MANY_REQUESTS, "입장 토큰이 필요합니다. 대기열 토큰을 먼저 발급하세요."),
  QUEUE_CAPACITY_EXCEEDED(
      "QUEUE_CAPACITY_EXCEEDED",
      HttpStatus.TOO_MANY_REQUESTS,
      "현재 동시 진입 상한에 도달했습니다. 잠시 후 다시 시도해 주세요."),
  QUEUE_TOKEN_INVALID(
      "QUEUE_TOKEN_INVALID", HttpStatus.TOO_MANY_REQUESTS, "유효하지 않은 대기열 토큰입니다. 토큰을 다시 발급해 주세요."),
  QUEUE_TOKEN_EXPIRED(
      "QUEUE_TOKEN_EXPIRED", HttpStatus.TOO_MANY_REQUESTS, "대기열 토큰이 만료되었습니다. 토큰을 다시 발급해 주세요."),
  QUEUE_TOKEN_REUSED(
      "QUEUE_TOKEN_REUSED", HttpStatus.TOO_MANY_REQUESTS, "이미 사용된 대기열 토큰입니다. 토큰을 다시 발급해 주세요."),
  RATE_LIMITED("RATE_LIMITED", HttpStatus.TOO_MANY_REQUESTS, "요청이 너무 많습니다. 잠시 후 다시 시도해 주세요."),
  BOT_PATTERN_DETECTED(
      "BOT_PATTERN_DETECTED", HttpStatus.TOO_MANY_REQUESTS, "비정상 요청 패턴이 감지되었습니다. 잠시 후 다시 시도해 주세요."),
  CAPTCHA_REQUIRED(
      "CAPTCHA_REQUIRED", HttpStatus.TOO_MANY_REQUESTS, "CAPTCHA 검증 토큰이 필요합니다. 검증 후 다시 시도해 주세요."),
  CAPTCHA_INVALID(
      "CAPTCHA_INVALID", HttpStatus.TOO_MANY_REQUESTS, "CAPTCHA 검증에 실패했습니다. 다시 시도해 주세요."),
  CAPTCHA_VERIFY_FAILED(
      "CAPTCHA_VERIFY_FAILED",
      HttpStatus.TOO_MANY_REQUESTS,
      "CAPTCHA 검증 서버와 통신하지 못했습니다. 잠시 후 다시 시도해 주세요."),
  TRAFFIC_BLOCKED("TRAFFIC_BLOCKED", HttpStatus.TOO_MANY_REQUESTS, "부정 예매 의심 요청으로 일시 차단되었습니다."),
  TRAFFIC_COOLDOWN(
      "TRAFFIC_COOLDOWN", HttpStatus.TOO_MANY_REQUESTS, "요청 패턴이 과도합니다. 잠시 후 다시 시도해 주세요.");

  private final String code;
  private final HttpStatus httpStatus;
  private final String message;

  TrafficErrorCode(String code, HttpStatus httpStatus, String message) {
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

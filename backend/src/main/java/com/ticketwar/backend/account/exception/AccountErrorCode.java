package com.ticketwar.backend.account.exception;

import com.ticketwar.backend.global.exception.ErrorCode;
import org.springframework.http.HttpStatus;

public enum AccountErrorCode implements ErrorCode {
  ACCOUNT_NOT_FOUND("ACCOUNT_NOT_FOUND", HttpStatus.NOT_FOUND, "계정을 찾을 수 없습니다."),
  ACCOUNT_INACTIVE("ACCOUNT_INACTIVE", HttpStatus.FORBIDDEN, "비활성화된 계정입니다."),
  ACCOUNT_PASSWORD_MISMATCH(
      "ACCOUNT_PASSWORD_MISMATCH", HttpStatus.BAD_REQUEST, "현재 비밀번호가 일치하지 않습니다."),
  ACCOUNT_SELF_ROLE_REVOKE_FORBIDDEN(
      "ACCOUNT_SELF_ROLE_REVOKE_FORBIDDEN", HttpStatus.BAD_REQUEST, "자기 자신의 권한은 회수할 수 없습니다."),
  ACCOUNT_ROLE_NOT_ASSIGNABLE(
      "ACCOUNT_ROLE_NOT_ASSIGNABLE", HttpStatus.BAD_REQUEST, "부여할 수 없는 권한입니다."),
  LEGAL_DOCUMENT_NOT_FOUND("LEGAL_DOCUMENT_NOT_FOUND", HttpStatus.NOT_FOUND, "약관 문서를 찾을 수 없습니다."),
  REQUIRED_AGREEMENT_CANNOT_BE_DISABLED(
      "REQUIRED_AGREEMENT_CANNOT_BE_DISABLED", HttpStatus.BAD_REQUEST, "필수 동의는 해제할 수 없습니다."),
  PASSWORD_RESET_NOT_SUPPORTED(
      "PASSWORD_RESET_NOT_SUPPORTED", HttpStatus.ACCEPTED, "비밀번호 재설정 요청이 접수되었습니다.");

  private final String code;
  private final HttpStatus httpStatus;
  private final String message;

  AccountErrorCode(String code, HttpStatus httpStatus, String message) {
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

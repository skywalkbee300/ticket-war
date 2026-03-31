package com.ticketwar.backend.global.exception;

import org.springframework.http.HttpStatus;
import org.springframework.validation.FieldError;

public enum ValidationErrorCode implements ErrorCode {
    REQUIRED_FIELD("VALIDATION_REQUIRED_FIELD", HttpStatus.BAD_REQUEST, "필수 입력값이 누락되었습니다."),
    INVALID_EMAIL_FORMAT("VALIDATION_INVALID_EMAIL_FORMAT", HttpStatus.BAD_REQUEST, "이메일 형식이 올바르지 않습니다."),
    PASSWORD_LENGTH("VALIDATION_PASSWORD_LENGTH", HttpStatus.BAD_REQUEST, "비밀번호는 4자 이상 100자 이하이어야 합니다."),
    PASSWORD_CHARSET("VALIDATION_PASSWORD_CHARSET", HttpStatus.BAD_REQUEST, "비밀번호는 영문, 숫자, 특수문자만 사용할 수 있습니다."),
    INVALID_INPUT("VALIDATION_INVALID_INPUT", HttpStatus.BAD_REQUEST, "요청 값 검증에 실패했습니다.");

    private final String code;
    private final HttpStatus httpStatus;
    private final String message;

    ValidationErrorCode(String code, HttpStatus httpStatus, String message) {
        this.code = code;
        this.httpStatus = httpStatus;
        this.message = message;
    }

    public static ValidationErrorCode from(FieldError fieldError) {
        if (fieldError == null) {
            return INVALID_INPUT;
        }

        String validationType = fieldError.getCode();
        String field = fieldError.getField();

        if ("NotBlank".equals(validationType)) {
            return REQUIRED_FIELD;
        }
        if ("Email".equals(validationType) && "email".equals(field)) {
            return INVALID_EMAIL_FORMAT;
        }
        if ("Size".equals(validationType) && "password".equals(field)) {
            return PASSWORD_LENGTH;
        }
        if ("Pattern".equals(validationType) && "password".equals(field)) {
            return PASSWORD_CHARSET;
        }

        return INVALID_INPUT;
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

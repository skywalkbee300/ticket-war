package com.ticketwar.backend.global.exception;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.validation.FieldError;

class ValidationErrorCodeTest {

  @Test
  void from_shouldMapKnownValidationTypes() {
    assertEquals(
        ValidationErrorCode.REQUIRED_FIELD, ValidationErrorCode.from(fieldError("NotBlank")));
    assertEquals(
        ValidationErrorCode.INVALID_EMAIL_FORMAT,
        ValidationErrorCode.from(fieldError("ValidEmail")));
    assertEquals(
        ValidationErrorCode.INVALID_EMAIL_FORMAT, ValidationErrorCode.from(fieldError("Email")));
    assertEquals(
        ValidationErrorCode.PASSWORD_LENGTH,
        ValidationErrorCode.from(fieldError("PasswordLength")));
    assertEquals(ValidationErrorCode.PASSWORD_LENGTH, ValidationErrorCode.from(fieldError("Size")));
    assertEquals(
        ValidationErrorCode.PASSWORD_CHARSET,
        ValidationErrorCode.from(fieldError("PasswordCharset")));
    assertEquals(
        ValidationErrorCode.PASSWORD_CHARSET, ValidationErrorCode.from(fieldError("Pattern")));
  }

  @Test
  void from_shouldReturnInvalidInput_whenFieldErrorNullOrUnknown() {
    assertEquals(ValidationErrorCode.INVALID_INPUT, ValidationErrorCode.from(null));
    assertEquals(
        ValidationErrorCode.INVALID_INPUT, ValidationErrorCode.from(fieldError("Unknown")));
  }

  @Test
  void getters_shouldExposeEnumMetadata() {
    ValidationErrorCode errorCode = ValidationErrorCode.PASSWORD_CHARSET;

    assertEquals("VALIDATION_PASSWORD_CHARSET", errorCode.getCode());
    assertEquals(HttpStatus.BAD_REQUEST, errorCode.getHttpStatus());
    assertEquals("비밀번호는 영문, 숫자, 특수문자만 사용할 수 있습니다.", errorCode.getMessage());
  }

  private FieldError fieldError(String code) {
    return new FieldError("request", "field", "value", false, new String[] {code}, null, "invalid");
  }
}

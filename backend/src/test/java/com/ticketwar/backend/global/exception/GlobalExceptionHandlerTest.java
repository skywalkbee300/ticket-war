package com.ticketwar.backend.global.exception;

import static org.assertj.core.api.Assertions.assertThat;

import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.core.MethodParameter;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.mock.http.MockHttpInputMessage;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.validation.BeanPropertyBindingResult;
import org.springframework.validation.BindException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;

class GlobalExceptionHandlerTest {

  private GlobalExceptionHandler handler;
  private MockHttpServletRequest request;

  @BeforeEach
  void setUp() {
    handler = new GlobalExceptionHandler();
    request = new MockHttpServletRequest("POST", "/api/v1/test");
  }

  @Test
  @DisplayName("로그 메시지에서 민감 키워드 값을 마스킹한다")
  void maskSensitiveMessage_shouldMaskSensitiveTokens() {
    String message =
        "invalid secret=abc123 token:jwt-token password=my-pass signature=sig cookie=session qrToken=qr credential=cred Authorization=Bearer real-token";

    String masked = GlobalExceptionHandler.maskSensitiveMessage(message);

    assertThat(masked).contains("secret=***");
    assertThat(masked).contains("token:***");
    assertThat(masked).contains("password=***");
    assertThat(masked).contains("signature=***");
    assertThat(masked).contains("cookie=***");
    assertThat(masked).contains("qrToken=***");
    assertThat(masked).contains("credential=***");
    assertThat(masked).contains("Authorization=Bearer ***");
    assertThat(masked).doesNotContain("abc123");
    assertThat(masked).doesNotContain("jwt-token");
    assertThat(masked).doesNotContain("my-pass");
    assertThat(masked).doesNotContain("signature=sig");
    assertThat(masked).doesNotContain("cookie=session");
    assertThat(masked).doesNotContain("qrToken=qr");
    assertThat(masked).doesNotContain("credential=cred");
    assertThat(masked).doesNotContain("real-token");
  }

  @Test
  @DisplayName("null 또는 빈 문자열은 그대로 반환한다")
  void maskSensitiveMessage_shouldReturnAsIsForNullOrBlank() {
    assertThat(GlobalExceptionHandler.maskSensitiveMessage(null)).isNull();
    assertThat(GlobalExceptionHandler.maskSensitiveMessage("")).isEmpty();
    assertThat(GlobalExceptionHandler.maskSensitiveMessage("   ")).isEqualTo("   ");
  }

  @Test
  @DisplayName("BusinessException은 에러코드와 상태를 ProblemDetail로 반환한다")
  void handleBusinessException_shouldReturnProblemDetail() {
    BusinessException exception = new BusinessException(CommonErrorCode.FORBIDDEN, "권한이 없는 요청입니다.");

    ResponseEntity<ProblemDetail> response = handler.handleBusinessException(exception, request);

    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
    assertThat(response.getBody()).isNotNull();
    assertThat(response.getBody().getProperties()).containsEntry("code", "COMMON_FORBIDDEN");
    assertThat(response.getBody().getDetail()).isEqualTo(CommonErrorCode.FORBIDDEN.getMessage());
  }

  @Test
  @DisplayName("BindException 검증 오류는 errors 목록과 count를 반환한다")
  @SuppressWarnings("unchecked")
  void handleValidationException_shouldReturnValidationErrorsForBindException() throws Exception {
    BeanPropertyBindingResult bindingResult =
        new BeanPropertyBindingResult(new Object(), "payload");
    bindingResult.addError(
        new FieldError(
            "payload", "email", null, false, new String[] {"NotBlank"}, null, "required"));
    bindingResult.addError(
        new FieldError("payload", "password", null, false, new String[] {"Size"}, null, "size"));
    BindException bindException = new BindException(bindingResult);

    ResponseEntity<ProblemDetail> response =
        handler.handleValidationException(bindException, request);

    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    assertThat(response.getBody()).isNotNull();
    assertThat(response.getBody().getProperties())
        .containsEntry("code", "VALIDATION_INVALID_INPUT");
    assertThat(response.getBody().getProperties()).containsEntry("errorCount", 2);
    List<Map<String, String>> errors =
        (List<Map<String, String>>) response.getBody().getProperties().get("errors");
    assertThat(errors).hasSize(2);
    assertThat(errors.get(0)).containsEntry("field", "email");
    assertThat(errors.get(0)).containsEntry("code", "VALIDATION_REQUIRED_FIELD");
    assertThat(errors.get(1)).containsEntry("field", "password");
    assertThat(errors.get(1)).containsEntry("code", "VALIDATION_PASSWORD_LENGTH");
  }

  @Test
  @DisplayName("MethodArgumentNotValidException도 동일한 검증 응답 형식을 따른다")
  void handleValidationException_shouldSupportMethodArgumentNotValidException() throws Exception {
    BeanPropertyBindingResult bindingResult =
        new BeanPropertyBindingResult(new Object(), "payload");
    bindingResult.addError(
        new FieldError("payload", "email", null, false, new String[] {"Email"}, null, "email"));

    Method method = TestController.class.getDeclaredMethod("testMethod", String.class);
    MethodParameter methodParameter = new MethodParameter(method, 0);
    MethodArgumentNotValidException exception =
        new MethodArgumentNotValidException(methodParameter, bindingResult);

    ResponseEntity<ProblemDetail> response = handler.handleValidationException(exception, request);

    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    assertThat(response.getBody()).isNotNull();
    assertThat(response.getBody().getProperties()).containsEntry("errorCount", 1);
  }

  @Test
  @DisplayName("중복 이메일 제약 위반은 AUTH_DUPLICATE_EMAIL로 매핑된다")
  void handleDataIntegrityViolation_shouldMapDuplicateEmail() {
    DataIntegrityViolationException exception =
        new DataIntegrityViolationException(
            "duplicate key value violates unique constraint \"users_email_key\"");

    ResponseEntity<ProblemDetail> response =
        handler.handleDataIntegrityViolation(exception, request);

    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
    assertThat(response.getBody()).isNotNull();
    assertThat(response.getBody().getProperties()).containsEntry("code", "AUTH_DUPLICATE_EMAIL");
  }

  @Test
  @DisplayName("매핑되지 않은 데이터 무결성 오류는 내부 서버 오류로 응답한다")
  void handleDataIntegrityViolation_shouldFallbackToInternalServerError() {
    DataIntegrityViolationException exception =
        new DataIntegrityViolationException("foreign key violation");

    ResponseEntity<ProblemDetail> response =
        handler.handleDataIntegrityViolation(exception, request);

    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
    assertThat(response.getBody()).isNotNull();
    assertThat(response.getBody().getProperties())
        .containsEntry("code", "COMMON_INTERNAL_SERVER_ERROR");
  }

  @Test
  @DisplayName("요청 본문 파싱 오류는 INVALID_REQUEST로 응답한다")
  void handleInvalidRequest_shouldReturnBadRequest() {
    HttpMessageNotReadableException exception =
        new HttpMessageNotReadableException(
            "invalid json body", new MockHttpInputMessage("{".getBytes(StandardCharsets.UTF_8)));

    ResponseEntity<ProblemDetail> response = handler.handleInvalidRequest(exception, request);

    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    assertThat(response.getBody()).isNotNull();
    assertThat(response.getBody().getProperties()).containsEntry("code", "COMMON_INVALID_REQUEST");
  }

  @Test
  @DisplayName("처리되지 않은 예외는 INTERNAL_SERVER_ERROR로 응답한다")
  void handleUnhandledException_shouldReturnInternalServerError() {
    RuntimeException exception = new RuntimeException("secret=abc123");

    ResponseEntity<ProblemDetail> response = handler.handleUnhandledException(exception, request);

    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
    assertThat(response.getBody()).isNotNull();
    assertThat(response.getBody().getProperties())
        .containsEntry("code", "COMMON_INTERNAL_SERVER_ERROR");
  }

  private static class TestController {
    @SuppressWarnings("unused")
    void testMethod(String email) {}
  }
}

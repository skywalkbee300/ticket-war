package com.ticketwar.backend.global.exception;

import com.ticketwar.backend.auth.exception.AuthErrorCode;
import jakarta.servlet.http.HttpServletRequest;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.BindException;
import org.springframework.validation.BindingResult;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
public class GlobalExceptionHandler {
  private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);
  private static final int MAX_VALIDATION_ERRORS = 5;
  private static final Pattern AUTHORIZATION_BEARER_PATTERN =
      Pattern.compile("(?i)(authorization\\s*[:=]\\s*)Bearer\\s+[A-Za-z0-9\\-._~+/]+=*");
  private static final Pattern SENSITIVE_KV_PATTERN =
      Pattern.compile(
          "(?i)(secret|token|password|signature|cookie|credential|qrToken|qr_token)(\\s*[:=]\\s*)([^,\\s]+)");
  private static final Pattern BEARER_PATTERN =
      Pattern.compile("(?i)Bearer\\s+[A-Za-z0-9\\-._~+/]+=*");

  @ExceptionHandler(BusinessException.class)
  public ResponseEntity<ProblemDetail> handleBusinessException(
      BusinessException exception, HttpServletRequest request) {
    ErrorCode errorCode = exception.getErrorCode();
    log.warn(
        "Business exception: method={}, uri={}, code={}, message={}",
        request.getMethod(),
        request.getRequestURI(),
        errorCode.getCode(),
        maskSensitiveMessage(exception.getMessage()));
    return ResponseEntity.status(errorCode.getHttpStatus())
        .body(ProblemDetails.of(errorCode, request.getRequestURI(), exception.getMessage()));
  }

  @ExceptionHandler({MethodArgumentNotValidException.class, BindException.class})
  public ResponseEntity<ProblemDetail> handleValidationException(
      Exception exception, HttpServletRequest request) {
    BindingResult bindingResult =
        exception instanceof MethodArgumentNotValidException methodArgumentNotValidException
            ? methodArgumentNotValidException.getBindingResult()
            : ((BindException) exception).getBindingResult();
    List<FieldError> fieldErrors = bindingResult.getFieldErrors();
    ValidationErrorCode errorCode = ValidationErrorCode.INVALID_INPUT;
    String message = "요청 값 검증에 실패했습니다.";
    log.warn(
        "Validation exception: method={}, uri={}, code={}, message={}",
        request.getMethod(),
        request.getRequestURI(),
        errorCode.getCode(),
        message);

    List<Map<String, String>> errors =
        fieldErrors.stream().limit(MAX_VALIDATION_ERRORS).map(this::toValidationErrorItem).toList();

    ProblemDetail problemDetail = ProblemDetails.of(errorCode, request.getRequestURI(), message);
    problemDetail.setProperty("errors", errors);
    problemDetail.setProperty("errorCount", fieldErrors.size());
    if (fieldErrors.size() > MAX_VALIDATION_ERRORS) {
      problemDetail.setProperty("truncated", true);
    }

    return ResponseEntity.status(errorCode.getHttpStatus()).body(problemDetail);
  }

  @ExceptionHandler(HttpMessageNotReadableException.class)
  public ResponseEntity<ProblemDetail> handleInvalidRequest(
      HttpMessageNotReadableException exception, HttpServletRequest request) {
    CommonErrorCode errorCode = CommonErrorCode.INVALID_REQUEST;
    log.warn(
        "Invalid request body: method={}, uri={}, code={}, message={}",
        request.getMethod(),
        request.getRequestURI(),
        errorCode.getCode(),
        errorCode.getMessage());
    return ResponseEntity.status(errorCode.getHttpStatus())
        .body(ProblemDetails.of(errorCode, request.getRequestURI()));
  }

  @ExceptionHandler(DataIntegrityViolationException.class)
  public ResponseEntity<ProblemDetail> handleDataIntegrityViolation(
      DataIntegrityViolationException exception, HttpServletRequest request) {
    if (isDuplicateEmailViolation(exception)) {
      AuthErrorCode errorCode = AuthErrorCode.DUPLICATE_EMAIL;
      log.warn(
          "Duplicate email violation: method={}, uri={}, code={}, message={}",
          request.getMethod(),
          request.getRequestURI(),
          errorCode.getCode(),
          errorCode.getMessage());
      return ResponseEntity.status(errorCode.getHttpStatus())
          .body(ProblemDetails.of(errorCode, request.getRequestURI()));
    }

    CommonErrorCode errorCode = CommonErrorCode.INTERNAL_SERVER_ERROR;
    log.error(
        "Data integrity violation(unmapped): method={}, uri={}, code={}, message={}",
        request.getMethod(),
        request.getRequestURI(),
        errorCode.getCode(),
        maskSensitiveMessage(exception.getMessage()),
        exception);
    return ResponseEntity.status(errorCode.getHttpStatus())
        .body(ProblemDetails.of(errorCode, request.getRequestURI()));
  }

  @ExceptionHandler(Exception.class)
  public ResponseEntity<ProblemDetail> handleUnhandledException(
      Exception exception, HttpServletRequest request) {
    CommonErrorCode errorCode = CommonErrorCode.INTERNAL_SERVER_ERROR;
    log.error(
        "Unhandled exception: method={}, uri={}, code={}, message={}",
        request.getMethod(),
        request.getRequestURI(),
        errorCode.getCode(),
        maskSensitiveMessage(exception.getMessage()),
        exception);
    return ResponseEntity.status(errorCode.getHttpStatus())
        .body(ProblemDetails.of(errorCode, request.getRequestURI()));
  }

  private boolean isDuplicateEmailViolation(Throwable throwable) {
    Throwable current = throwable;
    while (current != null) {
      String message = current.getMessage();
      if (message != null) {
        String lower = message.toLowerCase();
        boolean duplicateKey =
            lower.contains("duplicate key") || lower.contains("unique constraint");
        boolean emailKey =
            lower.contains("users_email_key")
                || lower.contains("(email)")
                || lower.contains(" email ");
        if (duplicateKey && emailKey) {
          return true;
        }
      }
      current = current.getCause();
    }
    return false;
  }

  private Map<String, String> toValidationErrorItem(FieldError fieldError) {
    ValidationErrorCode errorCode = ValidationErrorCode.from(fieldError);
    String message =
        fieldError.getDefaultMessage() != null
            ? fieldError.getDefaultMessage()
            : errorCode.getMessage();
    Map<String, String> item = new LinkedHashMap<>();
    item.put("field", fieldError.getField());
    item.put("code", errorCode.getCode());
    item.put("message", message);
    return item;
  }

  static String maskSensitiveMessage(String message) {
    if (message == null || message.isBlank()) {
      return message;
    }
    String masked = AUTHORIZATION_BEARER_PATTERN.matcher(message).replaceAll("$1Bearer ***");
    masked = SENSITIVE_KV_PATTERN.matcher(masked).replaceAll("$1$2***");
    return BEARER_PATTERN.matcher(masked).replaceAll("Bearer ***");
  }
}

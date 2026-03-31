package com.ticketwar.backend.global.exception;

import com.ticketwar.backend.auth.exception.AuthErrorCode;
import com.ticketwar.backend.global.response.ApiResponse;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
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

    @ExceptionHandler(BusinessException.class)
    public ResponseEntity<ApiResponse<Void>> handleBusinessException(
            BusinessException exception,
            HttpServletRequest request
    ) {
        ErrorCode errorCode = exception.getErrorCode();
        log.warn("Business exception: method={}, uri={}, code={}, message={}",
                request.getMethod(), request.getRequestURI(), errorCode.getCode(), exception.getMessage());
        return ResponseEntity
                .status(errorCode.getHttpStatus())
                .body(ApiResponse.error(errorCode.getCode(), exception.getMessage()));
    }

    @ExceptionHandler({MethodArgumentNotValidException.class, BindException.class})
    public ResponseEntity<ApiResponse<Void>> handleValidationException(
            Exception exception,
            HttpServletRequest request
    ) {
        BindingResult bindingResult = exception instanceof MethodArgumentNotValidException methodArgumentNotValidException
                ? methodArgumentNotValidException.getBindingResult()
                : ((BindException) exception).getBindingResult();
        FieldError firstFieldError = bindingResult.getFieldErrors().stream().findFirst().orElse(null);
        ValidationErrorCode errorCode = ValidationErrorCode.from(firstFieldError);
        String message = firstFieldError != null && firstFieldError.getDefaultMessage() != null
                ? firstFieldError.getDefaultMessage()
                : errorCode.getMessage();
        log.warn("Validation exception: method={}, uri={}, code={}, message={}",
                request.getMethod(), request.getRequestURI(), errorCode.getCode(), message);

        return ResponseEntity
                .status(errorCode.getHttpStatus())
                .body(ApiResponse.error(errorCode.getCode(), message));
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ApiResponse<Void>> handleInvalidRequest(
            HttpMessageNotReadableException exception,
            HttpServletRequest request
    ) {
        CommonErrorCode errorCode = CommonErrorCode.INVALID_REQUEST;
        log.warn("Invalid request body: method={}, uri={}, code={}, message={}",
                request.getMethod(), request.getRequestURI(), errorCode.getCode(), errorCode.getMessage());
        return ResponseEntity
                .status(errorCode.getHttpStatus())
                .body(ApiResponse.error(errorCode.getCode(), errorCode.getMessage()));
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ApiResponse<Void>> handleDataIntegrityViolation(
            DataIntegrityViolationException exception,
            HttpServletRequest request
    ) {
        if (isDuplicateEmailViolation(exception)) {
            AuthErrorCode errorCode = AuthErrorCode.DUPLICATE_EMAIL;
            log.warn("Duplicate email violation: method={}, uri={}, code={}, message={}",
                    request.getMethod(), request.getRequestURI(), errorCode.getCode(), errorCode.getMessage());
            return ResponseEntity
                    .status(errorCode.getHttpStatus())
                    .body(ApiResponse.error(errorCode.getCode(), errorCode.getMessage()));
        }

        CommonErrorCode errorCode = CommonErrorCode.INTERNAL_SERVER_ERROR;
        log.error("Data integrity violation(unmapped): method={}, uri={}, code={}, message={}",
                request.getMethod(), request.getRequestURI(), errorCode.getCode(), exception.getMessage(), exception);
        return ResponseEntity
                .status(errorCode.getHttpStatus())
                .body(ApiResponse.error(errorCode.getCode(), errorCode.getMessage()));
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiResponse<Void>> handleUnhandledException(
            Exception exception,
            HttpServletRequest request
    ) {
        CommonErrorCode errorCode = CommonErrorCode.INTERNAL_SERVER_ERROR;
        log.error("Unhandled exception: method={}, uri={}, code={}, message={}",
                request.getMethod(), request.getRequestURI(), errorCode.getCode(), exception.getMessage(), exception);
        return ResponseEntity
                .status(errorCode.getHttpStatus())
                .body(ApiResponse.error(errorCode.getCode(), errorCode.getMessage()));
    }

    private boolean isDuplicateEmailViolation(Throwable throwable) {
        Throwable current = throwable;
        while (current != null) {
            String message = current.getMessage();
            if (message != null) {
                String lower = message.toLowerCase();
                boolean duplicateKey = lower.contains("duplicate key") || lower.contains("unique constraint");
                boolean emailKey = lower.contains("users_email_key") || lower.contains("(email)") || lower.contains(" email ");
                if (duplicateKey && emailKey) {
                    return true;
                }
            }
            current = current.getCause();
        }
        return false;
    }
}

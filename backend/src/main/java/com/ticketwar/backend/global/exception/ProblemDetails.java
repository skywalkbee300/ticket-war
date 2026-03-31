package com.ticketwar.backend.global.exception;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.slf4j.MDC;

import java.net.URI;
import java.util.Locale;

public final class ProblemDetails {
    private ProblemDetails() {
    }

    public static ProblemDetail of(ErrorCode errorCode, String instancePath) {
        return of(errorCode, instancePath, errorCode.getMessage());
    }

    public static ProblemDetail of(ErrorCode errorCode, String instancePath, String detail) {
        return of(errorCode.getHttpStatus(), errorCode.getCode(), detail, instancePath);
    }

    public static ProblemDetail of(HttpStatus status, String code, String detail, String instancePath) {
        ProblemDetail problemDetail = ProblemDetail.forStatusAndDetail(status, detail);
        problemDetail.setType(URI.create("urn:ticketwar:error:" + toKebabCase(code)));
        problemDetail.setTitle(status.getReasonPhrase());
        if (instancePath != null) {
            problemDetail.setInstance(URI.create(instancePath));
        }
        problemDetail.setProperty("code", code);
        String traceId = MDC.get("traceId");
        if (traceId != null && !traceId.isBlank()) {
            problemDetail.setProperty("traceId", traceId);
        }
        return problemDetail;
    }

    private static String toKebabCase(String value) {
        return value.toLowerCase(Locale.ROOT).replace('_', '-');
    }
}

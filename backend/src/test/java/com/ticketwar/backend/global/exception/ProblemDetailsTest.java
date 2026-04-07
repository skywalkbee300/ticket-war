package com.ticketwar.backend.global.exception;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.net.URI;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;

class ProblemDetailsTest {

  @AfterEach
  void clearMdc() {
    MDC.clear();
  }

  @Test
  void of_shouldBuildFromErrorCodeAndInstancePath() {
    ProblemDetail detail = ProblemDetails.of(CommonErrorCode.NOT_FOUND, "/api/v1/resource/42");

    assertEquals(HttpStatus.NOT_FOUND.value(), detail.getStatus());
    assertEquals(HttpStatus.NOT_FOUND.getReasonPhrase(), detail.getTitle());
    assertEquals(CommonErrorCode.NOT_FOUND.getMessage(), detail.getDetail());
    assertEquals(URI.create("urn:ticketwar:error:common-not-found"), detail.getType());
    assertEquals(URI.create("/api/v1/resource/42"), detail.getInstance());
    assertEquals("COMMON_NOT_FOUND", detail.getProperties().get("code"));
    assertFalse(detail.getProperties().containsKey("traceId"));
  }

  @Test
  void of_shouldIncludeTraceId_whenMdcTraceIdIsPresent() {
    MDC.put("traceId", "trace-123");

    ProblemDetail detail =
        ProblemDetails.of(HttpStatus.BAD_REQUEST, "PAYMENT_REFUND_DEADLINE", "too late", null);

    assertEquals(HttpStatus.BAD_REQUEST.value(), detail.getStatus());
    assertEquals(HttpStatus.BAD_REQUEST.getReasonPhrase(), detail.getTitle());
    assertEquals("too late", detail.getDetail());
    assertEquals(URI.create("urn:ticketwar:error:payment-refund-deadline"), detail.getType());
    assertNull(detail.getInstance());
    assertEquals("PAYMENT_REFUND_DEADLINE", detail.getProperties().get("code"));
    assertEquals("trace-123", detail.getProperties().get("traceId"));
  }

  @Test
  void of_shouldSkipTraceId_whenMdcTraceIdIsBlank() {
    MDC.put("traceId", "   ");

    ProblemDetail detail =
        ProblemDetails.of(HttpStatus.BAD_REQUEST, "QUEUE_TOKEN_INVALID", "invalid token", null);

    assertFalse(detail.getProperties().containsKey("traceId"));
  }
}

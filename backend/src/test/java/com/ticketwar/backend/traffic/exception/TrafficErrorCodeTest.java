package com.ticketwar.backend.traffic.exception;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

class TrafficErrorCodeTest {

  @Test
  void values_shouldExposeCodeStatusAndMessage() {
    for (TrafficErrorCode errorCode : TrafficErrorCode.values()) {
      assertNotNull(errorCode.getCode());
      assertNotNull(errorCode.getHttpStatus());
      assertNotNull(errorCode.getMessage());
    }
  }

  @Test
  void queueRequired_shouldHaveExpectedMetadata() {
    assertEquals("QUEUE_REQUIRED", TrafficErrorCode.QUEUE_REQUIRED.getCode());
    assertEquals(HttpStatus.TOO_MANY_REQUESTS, TrafficErrorCode.QUEUE_REQUIRED.getHttpStatus());
  }

  @Test
  void queueTokenInvalid_shouldBeForbidden() {
    assertEquals(HttpStatus.FORBIDDEN, TrafficErrorCode.QUEUE_TOKEN_INVALID.getHttpStatus());
  }
}

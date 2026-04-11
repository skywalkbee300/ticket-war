package com.ticketwar.backend.global.exception;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class GlobalExceptionHandlerTest {

  @Test
  @DisplayName("로그 메시지에서 secret/token/password/authorization 값을 마스킹한다")
  void maskSensitiveMessage_shouldMaskSensitiveTokens() {
    String message =
        "invalid secret=abc123 token:jwt-token password=my-pass Authorization=Bearer real-token";

    String masked = GlobalExceptionHandler.maskSensitiveMessage(message);

    assertThat(masked).contains("secret=***");
    assertThat(masked).contains("token:***");
    assertThat(masked).contains("password=***");
    assertThat(masked).contains("Authorization=Bearer ***");
    assertThat(masked).doesNotContain("abc123");
    assertThat(masked).doesNotContain("jwt-token");
    assertThat(masked).doesNotContain("my-pass");
    assertThat(masked).doesNotContain("real-token");
  }

  @Test
  @DisplayName("null 또는 빈 문자열은 그대로 반환한다")
  void maskSensitiveMessage_shouldReturnAsIsForNullOrBlank() {
    assertThat(GlobalExceptionHandler.maskSensitiveMessage(null)).isNull();
    assertThat(GlobalExceptionHandler.maskSensitiveMessage("")).isEmpty();
    assertThat(GlobalExceptionHandler.maskSensitiveMessage("   ")).isEqualTo("   ");
  }
}

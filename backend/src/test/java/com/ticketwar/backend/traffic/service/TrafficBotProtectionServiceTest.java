package com.ticketwar.backend.traffic.service;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.ticketwar.backend.global.exception.BusinessException;
import com.ticketwar.backend.traffic.config.TrafficGuardProperties;
import com.ticketwar.backend.traffic.exception.TrafficErrorCode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

class TrafficBotProtectionServiceTest {

  private TrafficBotProtectionService service;
  private TrafficGuardProperties properties;

  @BeforeEach
  void setUp() {
    properties = new TrafficGuardProperties();
    properties.setBotProtectionEnabled(true);
    service = new TrafficBotProtectionService(properties);
  }

  @Test
  void verifyRequest_shouldPass_whenBrowserUserAgent() {
    MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/v1/queue/token");
    request.addHeader(
        "User-Agent",
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko)");

    assertDoesNotThrow(() -> service.verifyRequest(request));
  }

  @Test
  void verifyRequest_shouldThrow_whenUserAgentMissing() {
    MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/v1/queue/token");

    BusinessException exception =
        assertThrows(BusinessException.class, () -> service.verifyRequest(request));

    assertEquals(TrafficErrorCode.BOT_PATTERN_DETECTED, exception.getErrorCode());
  }

  @Test
  void verifyRequest_shouldThrow_whenBlockedKeywordDetected() {
    MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/v1/queue/token");
    request.addHeader("User-Agent", "curl/8.8.0");

    BusinessException exception =
        assertThrows(BusinessException.class, () -> service.verifyRequest(request));

    assertEquals(TrafficErrorCode.BOT_PATTERN_DETECTED, exception.getErrorCode());
  }

  @Test
  void verifyRequest_shouldSkip_whenBotProtectionDisabled() {
    properties.setBotProtectionEnabled(false);
    MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/v1/queue/token");

    assertDoesNotThrow(() -> service.verifyRequest(request));
  }
}

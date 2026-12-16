package com.ticketwar.backend.traffic.filter;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ticketwar.backend.global.exception.BusinessException;
import com.ticketwar.backend.traffic.config.TrafficGuardProperties;
import com.ticketwar.backend.traffic.exception.TrafficErrorCode;
import com.ticketwar.backend.traffic.service.QueueTokenPayload;
import com.ticketwar.backend.traffic.service.QueueTokenService;
import com.ticketwar.backend.traffic.service.TrafficBotProtectionService;
import com.ticketwar.backend.traffic.service.TrafficCaptchaService;
import com.ticketwar.backend.traffic.service.TrafficRateLimitService;
import com.ticketwar.backend.traffic.service.TrafficRiskAssessment;
import com.ticketwar.backend.traffic.service.TrafficRiskService;
import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.servlet.HandlerExceptionResolver;

@ExtendWith(MockitoExtension.class)
class TrafficGuardFilterTest {

  @Mock private QueueTokenService queueTokenService;
  @Mock private TrafficRateLimitService trafficRateLimitService;
  @Mock private TrafficBotProtectionService trafficBotProtectionService;
  @Mock private TrafficCaptchaService trafficCaptchaService;
  @Mock private TrafficRiskService trafficRiskService;
  @Mock private HandlerExceptionResolver handlerExceptionResolver;
  @Mock private FilterChain filterChain;

  private TrafficGuardProperties properties;
  private TrafficGuardFilter filter;

  @BeforeEach
  void setUp() {
    properties = new TrafficGuardProperties();
    properties.setEnabled(true);
    properties.setQueueTokenHeader("X-Queue-Token");
    properties.setRateLimitPerMinuteByIp(120);
    properties.setRateLimitPerMinuteByUser(60);
    properties.setQueueTokenIssueRateLimitPerMinuteByIp(40);
    properties.setQueueTokenIssueRateLimitPerMinuteByUser(20);

    filter =
        new TrafficGuardFilter(
            properties,
            queueTokenService,
            trafficRateLimitService,
            trafficBotProtectionService,
            trafficCaptchaService,
            trafficRiskService,
            handlerExceptionResolver);
    lenient()
        .when(trafficRiskService.inspectAndRecord(any(), any(), any(), any()))
        .thenReturn(new TrafficRiskAssessment(0, false, "ok"));
  }

  @AfterEach
  void tearDown() {
    SecurityContextHolder.clearContext();
  }

  @Test
  void redisOutageFailsClosedWithQueueUnavailable() throws Exception {
    when(trafficRiskService.inspectAndRecord(any(), any(), any(), any()))
        .thenThrow(
            new org.springframework.data.redis.RedisConnectionFailureException("unavailable"));
    var request = new MockHttpServletRequest("POST", "/api/v1/queue/token");
    var response = new MockHttpServletResponse();
    filter.doFilterInternal(request, response, filterChain);
    var error = org.mockito.ArgumentCaptor.forClass(BusinessException.class);
    verify(handlerExceptionResolver)
        .resolveException(eq(request), eq(response), isNull(), error.capture());
    org.junit.jupiter.api.Assertions.assertEquals(
        TrafficErrorCode.QUEUE_UNAVAILABLE, error.getValue().getErrorCode());
    verify(filterChain, never()).doFilter(any(), any());
  }

  @Test
  void shouldNotFilter_shouldReturnTrue_whenGuardDisabled() {
    properties.setEnabled(false);
    MockHttpServletRequest request =
        new MockHttpServletRequest("POST", "/api/v1/reservations/hold");

    assertTrue(filter.shouldNotFilter(request));
  }

  @Test
  void shouldNotFilter_shouldReturnTrue_whenMethodIsNotPost() {
    MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/v1/reservations/hold");

    assertTrue(filter.shouldNotFilter(request));
  }

  @Test
  void shouldNotFilter_shouldReturnFalse_whenGuardedPostPath() {
    MockHttpServletRequest request =
        new MockHttpServletRequest("POST", "/api/v1/reservations/hold");

    assertFalse(filter.shouldNotFilter(request));
  }

  @Test
  void shouldNotFilter_shouldReturnFalse_whenBatchHoldPath() {
    MockHttpServletRequest request =
        new MockHttpServletRequest("POST", "/api/v1/reservations/hold/batch");

    assertFalse(filter.shouldNotFilter(request));
  }

  @Test
  void shouldNotFilter_shouldReturnFalse_whenQueueTokenIssuePath() {
    MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/v1/queue/token");

    assertFalse(filter.shouldNotFilter(request));
  }

  @Test
  void doFilterInternal_shouldProceed_whenTokenIsValid() throws Exception {
    SecurityContextHolder.getContext()
        .setAuthentication(new UsernamePasswordAuthenticationToken(10L, "n/a"));

    MockHttpServletRequest request =
        new MockHttpServletRequest("POST", "/api/v1/reservations/hold");
    request.addHeader("User-Agent", "Mozilla/5.0");
    request.addHeader("X-Queue-Token", "queue-token");
    request.setRemoteAddr("127.0.0.1");
    MockHttpServletResponse response = new MockHttpServletResponse();

    when(queueTokenService.verifyActiveSession(10L, "queue-token"))
        .thenReturn(new QueueTokenPayload("jti", 10L, 1L, 9999999999L, "v1"));

    filter.doFilterInternal(request, response, filterChain);

    verify(trafficBotProtectionService).verifyRequest(request);
    verify(trafficRateLimitService)
        .verifyRequest(10L, "127.0.0.1", ":api:v1:reservations:hold", 120, 60);
    verify(trafficCaptchaService, never()).verifyToken(any(), any());
    verify(queueTokenService).verifyActiveSession(10L, "queue-token");
    verify(filterChain).doFilter(request, response);
    verify(handlerExceptionResolver, never()).resolveException(any(), any(), any(), any());
  }

  @Test
  void doFilterInternal_shouldResolveException_whenQueueHeaderMissing() throws Exception {
    SecurityContextHolder.getContext()
        .setAuthentication(new UsernamePasswordAuthenticationToken("12", "n/a"));

    MockHttpServletRequest request =
        new MockHttpServletRequest("POST", "/api/v1/reservations/hold");
    request.addHeader("User-Agent", "Mozilla/5.0");
    request.addHeader("X-Forwarded-For", "8.8.8.8, 1.1.1.1");
    request.setRemoteAddr("127.0.0.1");
    MockHttpServletResponse response = new MockHttpServletResponse();

    filter.doFilterInternal(request, response, filterChain);

    verify(trafficBotProtectionService).verifyRequest(request);
    verify(trafficRateLimitService)
        .verifyRequest(12L, "8.8.8.8", ":api:v1:reservations:hold", 120, 60);
    verify(trafficCaptchaService, never()).verifyToken(any(), any());
    verify(queueTokenService, never()).verifyActiveSession(any(), any());
    verify(handlerExceptionResolver)
        .resolveException(any(), any(), isNull(), any(BusinessException.class));
    verify(filterChain, never()).doFilter(request, response);
  }

  @Test
  void doFilterInternal_shouldRateLimitPaymentEntryWithoutQueueToken() throws Exception {
    SecurityContextHolder.getContext()
        .setAuthentication(new UsernamePasswordAuthenticationToken("abc", "n/a"));

    MockHttpServletRequest request =
        new MockHttpServletRequest("POST", "/api/v1/payments/entry/batch");
    request.addHeader("User-Agent", "Mozilla/5.0");
    request.setRemoteAddr("10.0.0.1");
    MockHttpServletResponse response = new MockHttpServletResponse();

    filter.doFilterInternal(request, response, filterChain);

    verify(trafficBotProtectionService).verifyRequest(request);
    verify(trafficRateLimitService)
        .verifyRequest(null, "10.0.0.1", ":api:v1:payments:entry:batch", 120, 60);
    verify(trafficCaptchaService, never()).verifyToken(any(), any());
    verify(queueTokenService, never()).verifyActiveSession(any(), any());
    verify(filterChain).doFilter(request, response);
    verify(handlerExceptionResolver, never()).resolveException(any(), any(), any(), any());
  }

  @Test
  void doFilterInternal_shouldResolveException_whenTokenConsumeFails() throws Exception {
    SecurityContextHolder.getContext()
        .setAuthentication(new UsernamePasswordAuthenticationToken(10L, "n/a"));

    MockHttpServletRequest request =
        new MockHttpServletRequest("POST", "/api/v1/reservations/hold");
    request.addHeader("User-Agent", "Mozilla/5.0");
    request.addHeader("X-Queue-Token", "queue-token");
    request.setRemoteAddr("127.0.0.1");
    MockHttpServletResponse response = new MockHttpServletResponse();

    when(queueTokenService.verifyActiveSession(10L, "queue-token"))
        .thenThrow(new BusinessException(TrafficErrorCode.QUEUE_TOKEN_REUSED));

    filter.doFilterInternal(request, response, filterChain);

    verify(trafficBotProtectionService).verifyRequest(request);
    verify(handlerExceptionResolver)
        .resolveException(any(), any(), isNull(), any(BusinessException.class));
    verify(filterChain, never()).doFilter(request, response);
  }

  @Test
  void doFilterInternal_shouldResolveException_whenTrafficRiskBlocked() throws Exception {
    SecurityContextHolder.getContext()
        .setAuthentication(new UsernamePasswordAuthenticationToken(10L, "n/a"));

    MockHttpServletRequest request =
        new MockHttpServletRequest("POST", "/api/v1/reservations/hold");
    request.addHeader("User-Agent", "Mozilla/5.0");
    request.addHeader("X-Queue-Token", "queue-token");
    request.setRemoteAddr("127.0.0.1");
    MockHttpServletResponse response = new MockHttpServletResponse();

    when(trafficRiskService.inspectAndRecord(
            10L, "127.0.0.1", "Mozilla/5.0", "/api/v1/reservations/hold"))
        .thenThrow(new BusinessException(TrafficErrorCode.TRAFFIC_BLOCKED));

    filter.doFilterInternal(request, response, filterChain);

    verify(handlerExceptionResolver)
        .resolveException(any(), any(), isNull(), any(BusinessException.class));
    verify(trafficBotProtectionService, never()).verifyRequest(request);
    verify(trafficRateLimitService, never()).verifyRequest(any(), any(), any(), anyInt(), anyInt());
    verify(queueTokenService, never()).verifyActiveSession(any(), any());
    verify(filterChain, never()).doFilter(request, response);
  }

  @Test
  void resolveClientIp_shouldUseRemoteAddr_whenForwardedHeaderBlank() throws Exception {
    SecurityContextHolder.getContext()
        .setAuthentication(new UsernamePasswordAuthenticationToken(10L, "n/a"));

    MockHttpServletRequest request =
        new MockHttpServletRequest("POST", "/api/v1/reservations/hold");
    request.addHeader("User-Agent", "Mozilla/5.0");
    request.addHeader("X-Forwarded-For", "   ");
    request.addHeader("X-Queue-Token", "queue-token");
    request.setRemoteAddr("127.0.0.9");
    MockHttpServletResponse response = new MockHttpServletResponse();

    when(queueTokenService.verifyActiveSession(10L, "queue-token"))
        .thenReturn(new QueueTokenPayload("jti", 10L, 1L, 9999999999L, "v1"));

    filter.doFilterInternal(request, response, filterChain);

    verify(trafficBotProtectionService).verifyRequest(request);
    verify(trafficRateLimitService)
        .verifyRequest(10L, "127.0.0.9", ":api:v1:reservations:hold", 120, 60);
    verify(trafficCaptchaService, never()).verifyToken(any(), any());
  }

  @Test
  void doFilterInternal_shouldVerifyCaptcha_whenIssuingQueueToken() throws Exception {
    SecurityContextHolder.getContext()
        .setAuthentication(new UsernamePasswordAuthenticationToken(11L, "n/a"));

    properties.setCaptchaEnabled(true);
    properties.setRiskBasedCaptchaEnabled(false);
    properties.setCaptchaTokenHeader("X-Captcha-Token");

    MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/v1/queue/token");
    request.addHeader("User-Agent", "Mozilla/5.0");
    request.addHeader("X-Captcha-Token", "captcha-token");
    request.setRemoteAddr("172.31.0.1");
    MockHttpServletResponse response = new MockHttpServletResponse();

    when(trafficRiskService.inspectAndRecord(
            11L, "172.31.0.1", "Mozilla/5.0", "/api/v1/queue/token"))
        .thenReturn(new TrafficRiskAssessment(0, true, "captcha"));

    filter.doFilterInternal(request, response, filterChain);

    verify(trafficBotProtectionService).verifyRequest(request);
    verify(trafficRateLimitService)
        .verifyRequest(eq(11L), eq("172.31.0.1"), eq(":api:v1:queue:token"), eq(40), eq(20));
    verify(trafficCaptchaService).verifyToken("captcha-token", "172.31.0.1");
    verify(queueTokenService, never()).verifyActiveSession(any(), any());
    verify(filterChain).doFilter(request, response);
    verify(handlerExceptionResolver, never()).resolveException(any(), any(), any(), any());
  }

  @Test
  void doFilterInternal_shouldRequireCaptcha_whenRiskAssessmentRequiresIt() throws Exception {
    SecurityContextHolder.getContext()
        .setAuthentication(new UsernamePasswordAuthenticationToken(11L, "n/a"));

    properties.setCaptchaEnabled(true);
    properties.setCaptchaTokenHeader("X-Captcha-Token");

    MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/v1/queue/token");
    request.addHeader("User-Agent", "Mozilla/5.0");
    request.addHeader("X-Captcha-Token", "captcha-token");
    request.setRemoteAddr("172.31.0.1");
    MockHttpServletResponse response = new MockHttpServletResponse();

    when(trafficRiskService.inspectAndRecord(
            11L, "172.31.0.1", "Mozilla/5.0", "/api/v1/queue/token"))
        .thenReturn(new TrafficRiskAssessment(80, true, "captcha"));

    filter.doFilterInternal(request, response, filterChain);

    verify(trafficCaptchaService).verifyToken("captcha-token", "172.31.0.1");
    verify(filterChain).doFilter(request, response);
  }

  @Test
  void doFilterInternal_shouldResolveException_whenBotPatternDetected() throws Exception {
    SecurityContextHolder.getContext()
        .setAuthentication(new UsernamePasswordAuthenticationToken(11L, "n/a"));

    MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/v1/queue/token");
    request.addHeader("User-Agent", "curl/8.0.0");
    request.setRemoteAddr("10.0.0.2");
    MockHttpServletResponse response = new MockHttpServletResponse();

    doThrow(new BusinessException(TrafficErrorCode.BOT_PATTERN_DETECTED))
        .when(trafficBotProtectionService)
        .verifyRequest(request);

    filter.doFilterInternal(request, response, filterChain);

    verify(handlerExceptionResolver)
        .resolveException(any(), any(), isNull(), any(BusinessException.class));
    verify(trafficRateLimitService, never()).verifyRequest(any(), any(), any(), anyInt(), anyInt());
    verify(queueTokenService, never()).verifyActiveSession(any(), any());
    verify(filterChain, never()).doFilter(request, response);
  }
}

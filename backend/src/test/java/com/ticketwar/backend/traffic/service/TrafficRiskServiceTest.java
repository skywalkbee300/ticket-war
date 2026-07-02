package com.ticketwar.backend.traffic.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ticketwar.backend.admin.audit.service.AdminAuditLogService;
import com.ticketwar.backend.global.exception.BusinessException;
import com.ticketwar.backend.traffic.config.TrafficGuardProperties;
import com.ticketwar.backend.traffic.dto.AdminTrafficBlockReleaseRequestDto;
import com.ticketwar.backend.traffic.dto.AdminTrafficBlockRuleRequestDto;
import com.ticketwar.backend.traffic.dto.AdminTrafficBlockRuleResponseDto;
import com.ticketwar.backend.traffic.entity.TrafficBlockRule;
import com.ticketwar.backend.traffic.entity.TrafficBlockTargetType;
import com.ticketwar.backend.traffic.exception.TrafficErrorCode;
import com.ticketwar.backend.traffic.repository.TrafficBlockRuleRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

@ExtendWith(MockitoExtension.class)
class TrafficRiskServiceTest {

  private static final Clock FIXED_CLOCK =
      Clock.fixed(Instant.parse("2026-07-01T00:00:00Z"), ZoneOffset.UTC);

  @Mock private StringRedisTemplate redisTemplate;
  @Mock private ValueOperations<String, String> valueOperations;
  @Mock private TrafficBlockRuleRepository trafficBlockRuleRepository;
  @Mock private AdminAuditLogService adminAuditLogService;

  private TrafficGuardProperties properties;
  private TrafficRiskService service;

  @BeforeEach
  void setUp() {
    properties = new TrafficGuardProperties();
    properties.setCaptchaEnabled(true);
    properties.setRiskDetectionEnabled(true);
    properties.setRiskBasedCaptchaEnabled(true);
    properties.setCaptchaRiskScoreThreshold(60);
    properties.setAutoBlockRiskScoreThreshold(100);
    properties.setSuspiciousQueueTokenRequestsPerMinuteByIp(2);
    properties.setSuspiciousSeatHoldRequestsPerMinuteByUser(2);
    lenient().when(redisTemplate.opsForValue()).thenReturn(valueOperations);
    lenient()
        .when(trafficBlockRuleRepository.findEffectiveRules(any(), anyString(), any()))
        .thenReturn(List.of());
    service =
        new TrafficRiskService(
            properties,
            redisTemplate,
            trafficBlockRuleRepository,
            adminAuditLogService,
            FIXED_CLOCK);
  }

  @Test
  void inspectAndRecord_shouldRequireCaptcha_whenQueueTokenRequestsAreSuspicious() {
    when(valueOperations.increment(anyString())).thenReturn(3L);

    TrafficRiskAssessment assessment =
        service.inspectAndRecord(null, "203.0.113.10", "Mozilla/5.0", "/api/v1/queue/token");

    assertEquals(70, assessment.riskScore());
    assertTrue(assessment.captchaRequired());
  }

  @Test
  void inspectAndRecord_shouldThrowBlocked_whenEffectiveBlockExists() {
    TrafficBlockRule rule =
        TrafficBlockRule.create(
            TrafficBlockTargetType.IP,
            "203.0.113.10",
            "manual block",
            0,
            OffsetDateTime.now(FIXED_CLOCK).plusMinutes(5),
            99L,
            OffsetDateTime.now(FIXED_CLOCK));
    when(trafficBlockRuleRepository.findEffectiveRules(
            TrafficBlockTargetType.IP, "203.0.113.10", OffsetDateTime.now(FIXED_CLOCK)))
        .thenReturn(List.of(rule));

    BusinessException exception =
        assertThrows(
            BusinessException.class,
            () ->
                service.inspectAndRecord(
                    7L, "203.0.113.10", "Mozilla/5.0", "/api/v1/reservations/hold"));

    assertEquals(TrafficErrorCode.TRAFFIC_BLOCKED, exception.getErrorCode());
  }

  @Test
  void inspectAndRecord_shouldCreateAutoCooldown_whenUserHoldRequestsAreSuspicious() {
    properties.setAutoBlockRiskScoreThreshold(80);
    when(valueOperations.increment(anyString())).thenReturn(1L, 3L);
    ArgumentCaptor<TrafficBlockRule> ruleCaptor = ArgumentCaptor.forClass(TrafficBlockRule.class);
    when(trafficBlockRuleRepository.save(ruleCaptor.capture()))
        .thenAnswer(invocation -> invocation.getArgument(0));

    BusinessException exception =
        assertThrows(
            BusinessException.class,
            () ->
                service.inspectAndRecord(
                    7L, "203.0.113.10", "Mozilla/5.0", "/api/v1/reservations/hold/batch"));

    assertEquals(TrafficErrorCode.TRAFFIC_COOLDOWN, exception.getErrorCode());
    TrafficBlockRule saved = ruleCaptor.getValue();
    assertEquals(TrafficBlockTargetType.USER, saved.getTargetType());
    assertEquals("7", saved.getTargetValue());
    assertTrue(saved.isEffectiveAt(OffsetDateTime.now(FIXED_CLOCK)));
    verify(adminAuditLogService)
        .record(
            null,
            "SYSTEM",
            "TRAFFIC_AUTO_BLOCKED",
            "TRAFFIC_BLOCK",
            "null",
            saved.getReason(),
            null,
            saved.getTargetType().name(),
            saved.getTargetValue());
  }

  @Test
  void createAndReleaseBlock_shouldAuditManualOperation() {
    when(trafficBlockRuleRepository.save(any()))
        .thenAnswer(invocation -> invocation.getArgument(0));
    AdminTrafficBlockRuleResponseDto created =
        service.createBlock(
            99L,
            "OPS_ADMIN",
            new AdminTrafficBlockRuleRequestDto("IP", "203.0.113.10", "abuse", 300L));

    assertEquals("IP", created.targetType());
    assertTrue(created.active());

    TrafficBlockRule rule =
        TrafficBlockRule.create(
            TrafficBlockTargetType.IP,
            "203.0.113.10",
            "abuse",
            0,
            OffsetDateTime.now(FIXED_CLOCK).plusMinutes(5),
            99L,
            OffsetDateTime.now(FIXED_CLOCK));
    when(trafficBlockRuleRepository.findById(1L)).thenReturn(Optional.of(rule));

    AdminTrafficBlockRuleResponseDto released =
        service.releaseBlock(
            99L, "OPS_ADMIN", 1L, new AdminTrafficBlockReleaseRequestDto("false positive"));

    assertFalse(released.active());
    verify(adminAuditLogService)
        .record(
            99L,
            "OPS_ADMIN",
            "TRAFFIC_BLOCK_RELEASED",
            "TRAFFIC_BLOCK",
            "null",
            "false positive",
            null,
            "IP",
            "203.0.113.10");
  }
}

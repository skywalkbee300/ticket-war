package com.ticketwar.backend.traffic.service;

import com.ticketwar.backend.admin.audit.service.AdminAuditLogService;
import com.ticketwar.backend.global.exception.BusinessException;
import com.ticketwar.backend.global.exception.CommonErrorCode;
import com.ticketwar.backend.traffic.config.TrafficGuardProperties;
import com.ticketwar.backend.traffic.dto.AdminTrafficBlockReleaseRequestDto;
import com.ticketwar.backend.traffic.dto.AdminTrafficBlockRuleListResponseDto;
import com.ticketwar.backend.traffic.dto.AdminTrafficBlockRuleRequestDto;
import com.ticketwar.backend.traffic.dto.AdminTrafficBlockRuleResponseDto;
import com.ticketwar.backend.traffic.entity.TrafficBlockRule;
import com.ticketwar.backend.traffic.entity.TrafficBlockTargetType;
import com.ticketwar.backend.traffic.exception.TrafficErrorCode;
import com.ticketwar.backend.traffic.repository.TrafficBlockRuleRepository;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.Locale;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TrafficRiskService {

  private static final String RISK_KEY_PREFIX = "traffic:risk:";

  private final TrafficGuardProperties properties;
  private final StringRedisTemplate redisTemplate;
  private final TrafficBlockRuleRepository trafficBlockRuleRepository;
  private final AdminAuditLogService adminAuditLogService;
  private final Clock clock;

  public TrafficRiskService(
      TrafficGuardProperties properties,
      StringRedisTemplate redisTemplate,
      TrafficBlockRuleRepository trafficBlockRuleRepository,
      AdminAuditLogService adminAuditLogService,
      Clock clock) {
    this.properties = properties;
    this.redisTemplate = redisTemplate;
    this.trafficBlockRuleRepository = trafficBlockRuleRepository;
    this.adminAuditLogService = adminAuditLogService;
    this.clock = clock;
  }

  @Transactional(noRollbackFor = BusinessException.class)
  public TrafficRiskAssessment inspectAndRecord(
      Long userId, String clientIp, String userAgent, String requestPath) {
    OffsetDateTime now = now();
    String normalizedIp = normalizeTargetValue(clientIp, "unknown");
    assertNotBlocked(TrafficBlockTargetType.IP, normalizedIp, now);
    if (userId != null) {
      assertNotBlocked(TrafficBlockTargetType.USER, String.valueOf(userId), now);
    }

    if (!properties.isRiskDetectionEnabled()) {
      return new TrafficRiskAssessment(0, false, "리스크 탐지가 비활성화되어 있습니다.");
    }

    int riskScore = calculateRiskScore(userId, normalizedIp, userAgent, requestPath);
    boolean captchaRequired =
        properties.isCaptchaEnabled()
            && (!properties.isRiskBasedCaptchaEnabled()
                || riskScore >= properties.getCaptchaRiskScoreThreshold());

    if (riskScore >= properties.getAutoBlockRiskScoreThreshold()) {
      createAutoBlock(userId, normalizedIp, riskScore, now);
      throw new BusinessException(TrafficErrorCode.TRAFFIC_COOLDOWN);
    }

    String message = captchaRequired ? "추가 CAPTCHA 인증이 필요합니다." : "요청 리스크가 허용 범위입니다.";
    return new TrafficRiskAssessment(riskScore, captchaRequired, message);
  }

  @Transactional(readOnly = true)
  public AdminTrafficBlockRuleListResponseDto getBlocks() {
    return new AdminTrafficBlockRuleListResponseDto(
        trafficBlockRuleRepository.findAllByOrderByCreatedAtDescIdDesc().stream()
            .map(rule -> toResponse(rule, now()))
            .toList());
  }

  @Transactional
  public AdminTrafficBlockRuleResponseDto createBlock(
      Long adminId, String actorRole, AdminTrafficBlockRuleRequestDto request) {
    TrafficBlockTargetType targetType = parseTargetType(request.targetType());
    String targetValue = normalizeTargetValue(request.targetValue(), null);
    if (targetValue == null) {
      throw new BusinessException(CommonErrorCode.INVALID_REQUEST, "차단 대상 값은 필수입니다.");
    }
    String reason = normalizeTargetValue(request.reason(), null);
    if (reason == null) {
      throw new BusinessException(CommonErrorCode.INVALID_REQUEST, "차단 사유는 필수입니다.");
    }
    OffsetDateTime now = now();
    OffsetDateTime expiresAt =
        request.expiresInSeconds() == null || request.expiresInSeconds() <= 0
            ? null
            : now.plusSeconds(request.expiresInSeconds());
    TrafficBlockRule saved =
        trafficBlockRuleRepository.save(
            TrafficBlockRule.create(targetType, targetValue, reason, 0, expiresAt, adminId, now));
    recordAudit(adminId, actorRole, "TRAFFIC_BLOCK_CREATED", saved, reason);
    return toResponse(saved, now);
  }

  @Transactional
  public AdminTrafficBlockRuleResponseDto releaseBlock(
      Long adminId, String actorRole, Long blockId, AdminTrafficBlockReleaseRequestDto request) {
    TrafficBlockRule rule =
        trafficBlockRuleRepository
            .findById(blockId)
            .orElseThrow(() -> new BusinessException(CommonErrorCode.NOT_FOUND));
    rule.release(adminId, request.reason(), now());
    recordAudit(adminId, actorRole, "TRAFFIC_BLOCK_RELEASED", rule, request.reason());
    return toResponse(rule, now());
  }

  private void assertNotBlocked(
      TrafficBlockTargetType targetType, String targetValue, OffsetDateTime now) {
    TrafficBlockRule effectiveRule =
        trafficBlockRuleRepository.findEffectiveRules(targetType, targetValue, now).stream()
            .findFirst()
            .orElse(null);
    if (effectiveRule != null) {
      throw new BusinessException(TrafficErrorCode.TRAFFIC_BLOCKED);
    }
  }

  private int calculateRiskScore(
      Long userId, String clientIp, String userAgent, String requestPath) {
    int riskScore = 0;
    if (userAgent == null || userAgent.isBlank()) {
      riskScore += 30;
    }
    String pathKey = requestPath == null ? "unknown" : requestPath.replace('/', ':');
    long ipPathCount = incrementCounter("ip:" + clientIp + ":" + pathKey);
    if ("/api/v1/queue/token".equals(requestPath)
        && ipPathCount > properties.getSuspiciousQueueTokenRequestsPerMinuteByIp()) {
      riskScore += 70;
    }
    if (userId != null) {
      long userPathCount = incrementCounter("user:" + userId + ":" + pathKey);
      if (requestPath != null
          && requestPath.startsWith("/api/v1/reservations/hold")
          && userPathCount > properties.getSuspiciousSeatHoldRequestsPerMinuteByUser()) {
        riskScore += 80;
      }
    }
    return riskScore;
  }

  private long incrementCounter(String keySuffix) {
    String key = RISK_KEY_PREFIX + keySuffix + ":" + (Instant.now(clock).getEpochSecond() / 60L);
    Long count = redisTemplate.opsForValue().increment(key);
    if (count != null && count == 1L) {
      redisTemplate.expire(key, Duration.ofMinutes(2));
    }
    return count == null ? 0L : count;
  }

  private void createAutoBlock(Long userId, String clientIp, int riskScore, OffsetDateTime now) {
    TrafficBlockTargetType targetType =
        userId == null ? TrafficBlockTargetType.IP : TrafficBlockTargetType.USER;
    String targetValue = userId == null ? clientIp : String.valueOf(userId);
    if (!trafficBlockRuleRepository.findEffectiveRules(targetType, targetValue, now).isEmpty()) {
      return;
    }
    OffsetDateTime expiresAt = now.plusSeconds(properties.getRiskCooldownSeconds());
    TrafficBlockRule saved =
        trafficBlockRuleRepository.save(
            TrafficBlockRule.create(
                targetType,
                targetValue,
                "risk-score=" + riskScore + " 자동 쿨다운",
                riskScore,
                expiresAt,
                null,
                now));
    adminAuditLogService.record(
        null,
        "SYSTEM",
        "TRAFFIC_AUTO_BLOCKED",
        "TRAFFIC_BLOCK",
        String.valueOf(saved.getId()),
        saved.getReason(),
        null,
        saved.getTargetType().name(),
        saved.getTargetValue());
  }

  private AdminTrafficBlockRuleResponseDto toResponse(TrafficBlockRule rule, OffsetDateTime now) {
    boolean effective = rule.isEffectiveAt(now);
    return new AdminTrafficBlockRuleResponseDto(
        rule.getId(),
        rule.getTargetType().name(),
        rule.getTargetValue(),
        rule.getReason(),
        rule.getRiskScore(),
        effective,
        rule.getExpiresAt(),
        rule.getCreatedBy(),
        rule.getCreatedAt(),
        rule.getReleasedBy(),
        rule.getReleasedAt(),
        rule.getReleaseReason());
  }

  private TrafficBlockTargetType parseTargetType(String value) {
    try {
      return TrafficBlockTargetType.valueOf(
          normalizeTargetValue(value, "").toUpperCase(Locale.ROOT));
    } catch (IllegalArgumentException exception) {
      throw new BusinessException(CommonErrorCode.INVALID_REQUEST);
    }
  }

  private String normalizeTargetValue(String value, String fallback) {
    if (value == null || value.isBlank()) {
      return fallback;
    }
    return value.trim();
  }

  private void recordAudit(
      Long adminId, String actorRole, String action, TrafficBlockRule rule, String reason) {
    adminAuditLogService.record(
        adminId,
        actorRole,
        action,
        "TRAFFIC_BLOCK",
        String.valueOf(rule.getId()),
        reason,
        null,
        rule.getTargetType().name(),
        rule.getTargetValue());
  }

  private OffsetDateTime now() {
    return OffsetDateTime.now(clock);
  }
}

package com.ticketwar.backend.traffic.service;

import com.ticketwar.backend.global.exception.BusinessException;
import com.ticketwar.backend.global.exception.CommonErrorCode;
import com.ticketwar.backend.traffic.config.TrafficGuardProperties;
import com.ticketwar.backend.traffic.dto.QueueStatusResponseDto;
import com.ticketwar.backend.traffic.dto.QueueTokenResponseDto;
import com.ticketwar.backend.traffic.exception.TrafficErrorCode;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.UUID;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

@Service
public class QueueTokenService {

  private static final String TOKEN_KEY_PREFIX = "traffic:queue:token:";
  private static final String USER_ACTIVE_TOKEN_KEY_PREFIX = "traffic:queue:user:";
  private static final String GAME_ACTIVE_ZSET_KEY_PREFIX = "traffic:queue:game:";
  private static final String TOKEN_VERSION = "v1";

  private final StringRedisTemplate redisTemplate;
  private final TrafficGuardProperties properties;
  private final QueueTokenCodec queueTokenCodec;

  public QueueTokenService(
      StringRedisTemplate redisTemplate,
      TrafficGuardProperties properties,
      QueueTokenCodec queueTokenCodec) {
    this.redisTemplate = redisTemplate;
    this.properties = properties;
    this.queueTokenCodec = queueTokenCodec;
  }

  public QueueTokenResponseDto issueToken(Long userId, Long gameId) {
    if (userId == null) {
      throw new BusinessException(CommonErrorCode.UNAUTHORIZED);
    }
    if (gameId == null || gameId <= 0) {
      throw new BusinessException(CommonErrorCode.INVALID_REQUEST);
    }

    cleanupExpiredPermits(gameId);

    String userActiveTokenKey = toUserActiveTokenKey(userId, gameId);
    String existingToken = redisTemplate.opsForValue().get(userActiveTokenKey);
    if (existingToken != null) {
      QueueTokenPayload payload = queueTokenCodec.decodeAndValidate(existingToken);
      String tokenKey = toTokenKey(payload.jti());
      if (Boolean.TRUE.equals(redisTemplate.hasKey(tokenKey))) {
        long activePermits = activePermits(gameId);
        return toResponse(existingToken, payload, activePermits);
      }
      redisTemplate.delete(userActiveTokenKey);
    }

    long activePermits = activePermits(gameId);
    if (activePermits >= properties.getMaxConcurrentPerGame()) {
      throw new BusinessException(TrafficErrorCode.QUEUE_CAPACITY_EXCEEDED);
    }

    long expiresAtEpochSeconds =
        Instant.now().plusSeconds(properties.getQueueTokenTtlSeconds()).getEpochSecond();
    String jti = UUID.randomUUID().toString().replace("-", "");
    QueueTokenPayload payload =
        new QueueTokenPayload(jti, userId, gameId, expiresAtEpochSeconds, TOKEN_VERSION);
    String encodedToken = queueTokenCodec.encode(payload);

    Duration ttl = Duration.ofSeconds(properties.getQueueTokenTtlSeconds());
    redisTemplate.opsForValue().set(toTokenKey(jti), userId + ":" + gameId, ttl);
    redisTemplate.opsForValue().set(userActiveTokenKey, encodedToken, ttl);
    redisTemplate.opsForZSet().add(toGameActiveZsetKey(gameId), jti, expiresAtEpochSeconds);
    redisTemplate.expire(toGameActiveZsetKey(gameId), ttl.multipliedBy(2));

    return toResponse(encodedToken, payload, activePermits(gameId));
  }

  public QueueStatusResponseDto getStatus(Long gameId) {
    if (gameId == null || gameId <= 0) {
      throw new BusinessException(CommonErrorCode.INVALID_REQUEST);
    }

    cleanupExpiredPermits(gameId);
    long activePermits = activePermits(gameId);
    int maxConcurrentPermits = properties.getMaxConcurrentPerGame();
    long queuePosition = calculateQueuePosition(activePermits);
    long estimatedWaitSeconds = estimateWaitSeconds(queuePosition);
    long availablePermits = Math.max(0L, maxConcurrentPermits - activePermits);

    return new QueueStatusResponseDto(
        gameId,
        activePermits,
        maxConcurrentPermits,
        availablePermits,
        queuePosition,
        estimatedWaitSeconds,
        properties.getQueueTokenHeader());
  }

  public QueueTokenPayload consumeToken(Long userId, String token) {
    if (userId == null) {
      throw new BusinessException(CommonErrorCode.UNAUTHORIZED);
    }

    QueueTokenPayload payload = queueTokenCodec.decodeAndValidate(token);
    if (!payload.userId().equals(userId)) {
      throw new BusinessException(TrafficErrorCode.QUEUE_TOKEN_INVALID);
    }

    String tokenValue = redisTemplate.opsForValue().get(toTokenKey(payload.jti()));
    String expectedValue = payload.userId() + ":" + payload.gameId();
    if (tokenValue == null) {
      throw new BusinessException(TrafficErrorCode.QUEUE_TOKEN_REUSED);
    }
    if (!expectedValue.equals(tokenValue)) {
      throw new BusinessException(TrafficErrorCode.QUEUE_TOKEN_INVALID);
    }

    Boolean deleted = redisTemplate.delete(toTokenKey(payload.jti()));
    if (!Boolean.TRUE.equals(deleted)) {
      throw new BusinessException(TrafficErrorCode.QUEUE_TOKEN_REUSED);
    }

    redisTemplate.delete(toUserActiveTokenKey(payload.userId(), payload.gameId()));
    redisTemplate.opsForZSet().remove(toGameActiveZsetKey(payload.gameId()), payload.jti());
    return payload;
  }

  public long activePermits(Long gameId) {
    Long count = redisTemplate.opsForZSet().zCard(toGameActiveZsetKey(gameId));
    return count != null ? count : 0L;
  }

  private void cleanupExpiredPermits(Long gameId) {
    redisTemplate
        .opsForZSet()
        .removeRangeByScore(
            toGameActiveZsetKey(gameId), Double.NEGATIVE_INFINITY, Instant.now().getEpochSecond());
  }

  private QueueTokenResponseDto toResponse(
      String token, QueueTokenPayload payload, long activePermits) {
    long queuePosition = calculateQueuePosition(activePermits);
    long estimatedWaitSeconds = estimateWaitSeconds(queuePosition);
    return new QueueTokenResponseDto(
        token,
        payload.gameId(),
        OffsetDateTime.ofInstant(
            Instant.ofEpochSecond(payload.expiresAtEpochSeconds()), ZoneOffset.UTC),
        activePermits,
        properties.getMaxConcurrentPerGame(),
        queuePosition,
        estimatedWaitSeconds,
        properties.getQueueTokenHeader());
  }

  private long calculateQueuePosition(long activePermits) {
    return activePermits >= properties.getMaxConcurrentPerGame() ? 1L : 0L;
  }

  private long estimateWaitSeconds(long queuePosition) {
    if (queuePosition <= 0) {
      return 0L;
    }
    return properties.getQueueTokenTtlSeconds();
  }

  private String toTokenKey(String jti) {
    return TOKEN_KEY_PREFIX + jti;
  }

  private String toUserActiveTokenKey(Long userId, Long gameId) {
    return USER_ACTIVE_TOKEN_KEY_PREFIX + gameId + ":" + userId;
  }

  private String toGameActiveZsetKey(Long gameId) {
    return GAME_ACTIVE_ZSET_KEY_PREFIX + gameId;
  }
}

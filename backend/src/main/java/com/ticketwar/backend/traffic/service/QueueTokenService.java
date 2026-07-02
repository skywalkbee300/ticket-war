package com.ticketwar.backend.traffic.service;

import com.ticketwar.backend.global.exception.BusinessException;
import com.ticketwar.backend.global.exception.CommonErrorCode;
import com.ticketwar.backend.traffic.config.TrafficGuardProperties;
import com.ticketwar.backend.traffic.dto.QueueStatusResponseDto;
import com.ticketwar.backend.traffic.dto.QueueTokenResponseDto;
import com.ticketwar.backend.traffic.exception.TrafficErrorCode;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Set;
import java.util.UUID;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

@Service
public class QueueTokenService {

  private static final String TOKEN_KEY_PREFIX = "traffic:queue:token:";
  private static final String USER_ACTIVE_TOKEN_KEY_PREFIX = "traffic:queue:user:";
  private static final String GAME_ACTIVE_ZSET_KEY_PREFIX = "traffic:queue:game:active:";
  private static final String GAME_WAITING_ZSET_KEY_PREFIX = "traffic:queue:game:waiting:";
  private static final String GAME_WAITING_SEQ_KEY_PREFIX = "traffic:queue:game:waiting:seq:";
  private static final int WAITING_CAPACITY_MULTIPLIER = 20;
  private static final String TOKEN_VERSION = "v2";

  private final StringRedisTemplate redisTemplate;
  private final TrafficGuardProperties properties;
  private final QueueTokenCodec queueTokenCodec;
  private final Clock clock;

  public QueueTokenService(
      StringRedisTemplate redisTemplate,
      TrafficGuardProperties properties,
      QueueTokenCodec queueTokenCodec,
      Clock clock) {
    this.redisTemplate = redisTemplate;
    this.properties = properties;
    this.queueTokenCodec = queueTokenCodec;
    this.clock = clock;
  }

  public QueueTokenResponseDto issueToken(Long userId, Long gameId) {
    if (userId == null) {
      throw new BusinessException(CommonErrorCode.UNAUTHORIZED);
    }
    if (gameId == null || gameId <= 0) {
      throw new BusinessException(CommonErrorCode.INVALID_REQUEST);
    }

    refreshQueue(gameId);

    String userActiveTokenKey = toUserActiveTokenKey(userId, gameId);
    String existingToken = redisTemplate.opsForValue().get(userActiveTokenKey);
    if (existingToken != null) {
      QueueTokenPayload payload = decodeExistingToken(existingToken);
      if (payload != null) {
        String tokenKey = toTokenKey(payload.jti());
        if (Boolean.TRUE.equals(redisTemplate.hasKey(tokenKey))) {
          QueueSnapshot snapshot = resolveQueueSnapshot(gameId, payload.jti());
          if (snapshot != null) {
            return toResponse(
                existingToken, payload, snapshot.activePermits(), snapshot.queuePosition());
          }
        }
        cleanupTokenMembership(gameId, payload.jti());
      }
      redisTemplate.delete(userActiveTokenKey);
    }

    long activePermits = activePermits(gameId);
    long waitingPermits = waitingPermits(gameId);
    long waitingCapacity =
        (long) properties.getMaxConcurrentPerGame() * WAITING_CAPACITY_MULTIPLIER;
    if (waitingPermits >= waitingCapacity) {
      throw new BusinessException(TrafficErrorCode.QUEUE_CAPACITY_EXCEEDED);
    }

    long expiresAtEpochSeconds =
        nowInstant().plusSeconds(properties.getQueueTokenTtlSeconds()).getEpochSecond();
    String jti = UUID.randomUUID().toString().replace("-", "");
    QueueTokenPayload payload =
        new QueueTokenPayload(jti, userId, gameId, expiresAtEpochSeconds, TOKEN_VERSION);
    String encodedToken = queueTokenCodec.encode(payload);

    Duration ttl = Duration.ofSeconds(properties.getQueueTokenTtlSeconds());
    redisTemplate
        .opsForValue()
        .set(toTokenKey(jti), toTokenBindingValue(userId, gameId, expiresAtEpochSeconds), ttl);
    redisTemplate.opsForValue().set(userActiveTokenKey, encodedToken, ttl);
    long queuePosition;
    if (activePermits < properties.getMaxConcurrentPerGame()) {
      redisTemplate.opsForZSet().add(toGameActiveZsetKey(gameId), jti, expiresAtEpochSeconds);
      queuePosition = 0L;
    } else {
      Long waitingSequence =
          redisTemplate.opsForValue().increment(toGameWaitingSequenceKey(gameId));
      long waitingScore = waitingSequence != null ? waitingSequence : nowInstant().toEpochMilli();
      redisTemplate.opsForZSet().add(toGameWaitingZsetKey(gameId), jti, waitingScore);
      queuePosition = resolveWaitingQueuePosition(gameId, jti);
    }
    redisTemplate.expire(toGameActiveZsetKey(gameId), ttl.multipliedBy(2));
    redisTemplate.expire(toGameWaitingZsetKey(gameId), ttl.multipliedBy(2));

    return toResponse(encodedToken, payload, activePermits(gameId), queuePosition);
  }

  public QueueStatusResponseDto getStatus(Long gameId) {
    if (gameId == null || gameId <= 0) {
      throw new BusinessException(CommonErrorCode.INVALID_REQUEST);
    }

    refreshQueue(gameId);
    long activePermits = activePermits(gameId);
    long waitingPermits = waitingPermits(gameId);
    int maxConcurrentPermits = properties.getMaxConcurrentPerGame();
    long queuePosition = activePermits < maxConcurrentPermits ? 0L : waitingPermits + 1L;
    long estimatedWaitSeconds = estimateWaitSeconds(queuePosition, maxConcurrentPermits);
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

  public QueueTokenPayload verifyActiveSession(Long userId, String token) {
    if (userId == null) {
      throw new BusinessException(CommonErrorCode.UNAUTHORIZED);
    }

    QueueTokenPayload payload = queueTokenCodec.decodeAndValidate(token);
    refreshQueue(payload.gameId());
    if (!payload.userId().equals(userId)) {
      throw new BusinessException(TrafficErrorCode.QUEUE_TOKEN_INVALID);
    }

    String tokenValue = redisTemplate.opsForValue().get(toTokenKey(payload.jti()));
    if (tokenValue == null) {
      throw new BusinessException(TrafficErrorCode.QUEUE_TOKEN_REUSED);
    }
    TokenBinding binding = parseTokenBinding(tokenValue);
    if (binding == null
        || !binding.userId().equals(payload.userId())
        || !binding.gameId().equals(payload.gameId())) {
      throw new BusinessException(TrafficErrorCode.QUEUE_TOKEN_INVALID);
    }

    Double activeScore =
        redisTemplate.opsForZSet().score(toGameActiveZsetKey(payload.gameId()), payload.jti());
    if (activeScore == null) {
      Double waitingScore =
          redisTemplate.opsForZSet().score(toGameWaitingZsetKey(payload.gameId()), payload.jti());
      if (waitingScore != null) {
        throw new BusinessException(TrafficErrorCode.QUEUE_REQUIRED);
      }
      throw new BusinessException(TrafficErrorCode.QUEUE_TOKEN_EXPIRED);
    }

    return payload;
  }

  public QueueTokenPayload consumeToken(Long userId, String token) {
    return verifyActiveSession(userId, token);
  }

  public void releaseSession(Long userId, Long gameId) {
    if (userId == null) {
      throw new BusinessException(CommonErrorCode.UNAUTHORIZED);
    }
    if (gameId == null || gameId <= 0) {
      throw new BusinessException(CommonErrorCode.INVALID_REQUEST);
    }

    refreshQueue(gameId);
    String userActiveTokenKey = toUserActiveTokenKey(userId, gameId);
    String token = redisTemplate.opsForValue().get(userActiveTokenKey);
    if (token == null) {
      return;
    }

    QueueTokenPayload payload = decodeExistingToken(token);
    if (payload == null || !payload.userId().equals(userId) || !payload.gameId().equals(gameId)) {
      redisTemplate.delete(userActiveTokenKey);
      return;
    }

    cleanupTokenArtifacts(
        payload.jti(),
        new TokenBinding(payload.userId(), payload.gameId(), payload.expiresAtEpochSeconds()));
    cleanupTokenMembership(payload.gameId(), payload.jti());
    promoteWaitingTokens(payload.gameId());
  }

  public long activePermits(Long gameId) {
    Long count = redisTemplate.opsForZSet().zCard(toGameActiveZsetKey(gameId));
    return count != null ? count : 0L;
  }

  public long waitingPermits(Long gameId) {
    Long count = redisTemplate.opsForZSet().zCard(toGameWaitingZsetKey(gameId));
    return count != null ? count : 0L;
  }

  private void refreshQueue(Long gameId) {
    cleanupExpiredActivePermits(gameId);
    cleanupStaleEntries(gameId, toGameActiveZsetKey(gameId));
    cleanupStaleEntries(gameId, toGameWaitingZsetKey(gameId));
    promoteWaitingTokens(gameId);
  }

  private void cleanupExpiredActivePermits(Long gameId) {
    String activeKey = toGameActiveZsetKey(gameId);
    Set<String> expiredJtis =
        redisTemplate
            .opsForZSet()
            .rangeByScore(activeKey, Double.NEGATIVE_INFINITY, nowInstant().getEpochSecond());
    if (expiredJtis == null || expiredJtis.isEmpty()) {
      return;
    }

    for (String jti : expiredJtis) {
      TokenBinding binding = parseTokenBinding(redisTemplate.opsForValue().get(toTokenKey(jti)));
      cleanupTokenArtifacts(jti, binding);
      redisTemplate.opsForZSet().remove(activeKey, jti);
    }
  }

  private void cleanupStaleEntries(Long gameId, String queueKey) {
    Set<String> entries = redisTemplate.opsForZSet().range(queueKey, 0, -1);
    if (entries == null || entries.isEmpty()) {
      return;
    }

    long nowEpochSeconds = nowInstant().getEpochSecond();
    for (String jti : entries) {
      String tokenValue = redisTemplate.opsForValue().get(toTokenKey(jti));
      if (tokenValue == null) {
        redisTemplate.opsForZSet().remove(queueKey, jti);
        continue;
      }

      TokenBinding binding = parseTokenBinding(tokenValue);
      if (binding == null
          || !binding.gameId().equals(gameId)
          || (binding.expiresAtEpochSeconds() > 0
              && binding.expiresAtEpochSeconds() <= nowEpochSeconds)) {
        cleanupTokenArtifacts(jti, binding);
        redisTemplate.opsForZSet().remove(queueKey, jti);
      }
    }
  }

  private void promoteWaitingTokens(Long gameId) {
    int maxConcurrentPermits = properties.getMaxConcurrentPerGame();
    long active = activePermits(gameId);
    if (active >= maxConcurrentPermits) {
      return;
    }

    while (active < maxConcurrentPermits) {
      Set<String> firstWaiting =
          redisTemplate.opsForZSet().range(toGameWaitingZsetKey(gameId), 0, 0);
      if (firstWaiting == null || firstWaiting.isEmpty()) {
        return;
      }

      String jti = firstWaiting.iterator().next();
      String tokenValue = redisTemplate.opsForValue().get(toTokenKey(jti));
      TokenBinding binding = parseTokenBinding(tokenValue);
      if (binding == null
          || !binding.gameId().equals(gameId)
          || (binding.expiresAtEpochSeconds() > 0
              && binding.expiresAtEpochSeconds() <= nowInstant().getEpochSecond())) {
        cleanupTokenArtifacts(jti, binding);
        redisTemplate.opsForZSet().remove(toGameWaitingZsetKey(gameId), jti);
        continue;
      }

      redisTemplate.opsForZSet().remove(toGameWaitingZsetKey(gameId), jti);
      redisTemplate
          .opsForZSet()
          .add(
              toGameActiveZsetKey(gameId),
              jti,
              resolveTokenExpiryEpoch(binding, nowInstant().getEpochSecond()));
      active += 1;
    }
  }

  private QueueSnapshot resolveQueueSnapshot(Long gameId, String jti) {
    long activePermits = activePermits(gameId);
    Double activeScore = redisTemplate.opsForZSet().score(toGameActiveZsetKey(gameId), jti);
    if (activeScore != null) {
      return new QueueSnapshot(activePermits, 0L);
    }

    Long waitingRank = redisTemplate.opsForZSet().rank(toGameWaitingZsetKey(gameId), jti);
    if (waitingRank == null) {
      return null;
    }
    return new QueueSnapshot(activePermits, waitingRank + 1L);
  }

  private long resolveWaitingQueuePosition(Long gameId, String jti) {
    Long waitingRank = redisTemplate.opsForZSet().rank(toGameWaitingZsetKey(gameId), jti);
    if (waitingRank != null) {
      return waitingRank + 1L;
    }
    return Math.max(1L, waitingPermits(gameId));
  }

  private QueueTokenPayload decodeExistingToken(String existingToken) {
    try {
      return queueTokenCodec.decodeAndValidate(existingToken);
    } catch (BusinessException exception) {
      return null;
    }
  }

  private void cleanupTokenMembership(Long gameId, String jti) {
    redisTemplate.opsForZSet().remove(toGameActiveZsetKey(gameId), jti);
    redisTemplate.opsForZSet().remove(toGameWaitingZsetKey(gameId), jti);
  }

  private void cleanupTokenArtifacts(String jti, TokenBinding binding) {
    redisTemplate.delete(toTokenKey(jti));
    if (binding != null) {
      redisTemplate.delete(toUserActiveTokenKey(binding.userId(), binding.gameId()));
    }
  }

  private QueueTokenResponseDto toResponse(
      String token, QueueTokenPayload payload, long activePermits, long queuePosition) {
    long estimatedWaitSeconds =
        estimateWaitSeconds(queuePosition, properties.getMaxConcurrentPerGame());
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

  private long estimateWaitSeconds(long queuePosition, int maxConcurrentPermits) {
    if (queuePosition <= 0) {
      return 0L;
    }
    long slotsPerWindow = Math.max(1L, maxConcurrentPermits);
    long processingWindowSeconds = Math.max(1L, properties.getQueueTokenTtlSeconds() / 2L);
    long rounds = ((queuePosition - 1L) / slotsPerWindow) + 1L;
    return rounds * processingWindowSeconds;
  }

  private long resolveTokenExpiryEpoch(TokenBinding binding, long nowEpochSeconds) {
    if (binding.expiresAtEpochSeconds() > 0) {
      return binding.expiresAtEpochSeconds();
    }
    return nowEpochSeconds + properties.getQueueTokenTtlSeconds();
  }

  private Instant nowInstant() {
    return Instant.now(clock);
  }

  private TokenBinding parseTokenBinding(String tokenValue) {
    if (tokenValue == null || tokenValue.isBlank()) {
      return null;
    }
    String[] parts = tokenValue.split(":");
    if (parts.length < 2) {
      return null;
    }
    try {
      long userId = Long.parseLong(parts[0]);
      long gameId = Long.parseLong(parts[1]);
      long expiresAt = parts.length >= 3 ? Long.parseLong(parts[2]) : 0L;
      return new TokenBinding(userId, gameId, expiresAt);
    } catch (NumberFormatException exception) {
      return null;
    }
  }

  private String toTokenBindingValue(Long userId, Long gameId, long expiresAtEpochSeconds) {
    return userId + ":" + gameId + ":" + expiresAtEpochSeconds;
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

  private String toGameWaitingZsetKey(Long gameId) {
    return GAME_WAITING_ZSET_KEY_PREFIX + gameId;
  }

  private String toGameWaitingSequenceKey(Long gameId) {
    return GAME_WAITING_SEQ_KEY_PREFIX + gameId;
  }

  private record QueueSnapshot(long activePermits, long queuePosition) {}

  private record TokenBinding(Long userId, Long gameId, long expiresAtEpochSeconds) {}
}

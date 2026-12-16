package com.ticketwar.backend.traffic.service;

import com.ticketwar.backend.global.exception.BusinessException;
import com.ticketwar.backend.global.exception.CommonErrorCode;
import com.ticketwar.backend.traffic.config.TrafficGuardProperties;
import com.ticketwar.backend.traffic.dto.QueueStatusResponseDto;
import com.ticketwar.backend.traffic.dto.QueueTokenResponseDto;
import com.ticketwar.backend.traffic.exception.TrafficErrorCode;
import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import java.util.function.Supplier;
import org.springframework.core.io.ClassPathResource;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Service;

@Service
public class QueueTokenService {
  private static final String TOKEN_PREFIX = "traffic:queue:token:";
  private static final String USER_PREFIX = "traffic:queue:user:";
  private static final String ACTIVE_PREFIX = "traffic:queue:game:active:";
  private static final String WAITING_PREFIX = "traffic:queue:game:waiting:";
  private static final String SEQUENCE_PREFIX = "traffic:queue:game:waiting:seq:";
  private static final DefaultRedisScript<List> ADMIT = script("queue-admit.lua", List.class);
  private static final DefaultRedisScript<Long> PROMOTE = script("queue-promote.lua", Long.class);
  private static final DefaultRedisScript<Long> RELEASE = script("queue-release.lua", Long.class);
  private static final DefaultRedisScript<String> VERIFY = script("queue-verify.lua", String.class);
  private final StringRedisTemplate redis;
  private final TrafficGuardProperties properties;
  private final QueueTokenCodec codec;
  private final Clock clock;

  public QueueTokenService(
      StringRedisTemplate redis,
      TrafficGuardProperties properties,
      QueueTokenCodec codec,
      Clock clock) {
    this.redis = redis;
    this.properties = properties;
    this.codec = codec;
    this.clock = clock;
  }

  private static <T> DefaultRedisScript<T> script(String name, Class<T> type) {
    var script = new DefaultRedisScript<T>();
    script.setLocation(new ClassPathResource("redis/" + name));
    script.setResultType(type);
    return script;
  }

  public QueueTokenResponseDto issueToken(Long userId, Long gameId) {
    requireUser(userId);
    requireGame(gameId);
    return withRedis(
        () -> {
          refresh(gameId);
          for (int attempt = 0; attempt < 8; attempt++) {
            String existing = redis.opsForValue().get(userKey(userId, gameId));
            QueueTokenPayload previous = existingPayload(existing, userId, gameId);
            long now = Instant.now(clock).getEpochSecond();
            var candidate =
                new QueueTokenPayload(
                    UUID.randomUUID().toString().replace("-", ""),
                    userId,
                    gameId,
                    now + properties.getQueueTokenTtlSeconds(),
                    "v2");
            String encoded = codec.encode(candidate);
            List<?> result =
                redis.execute(
                    ADMIT,
                    List.of(
                        userKey(userId, gameId),
                        TOKEN_PREFIX + candidate.jti(),
                        ACTIVE_PREFIX + gameId,
                        WAITING_PREFIX + gameId,
                        SEQUENCE_PREFIX + gameId),
                    existing == null ? "" : existing,
                    candidate.jti(),
                    encoded,
                    userId + ":" + gameId + ":" + candidate.expiresAtEpochSeconds(),
                    String.valueOf(properties.getQueueTokenTtlSeconds()),
                    String.valueOf(properties.getMaxConcurrentPerGame()),
                    String.valueOf(candidate.expiresAtEpochSeconds()),
                    String.valueOf(now),
                    previous == null ? "" : previous.jti(),
                    String.valueOf(userId),
                    String.valueOf(gameId),
                    TOKEN_PREFIX,
                    previous == null ? "0" : String.valueOf(previous.expiresAtEpochSeconds()));
            if (result == null || result.isEmpty()) throw unavailable();
            String status = result.getFirst().toString();
            if ("RETRY".equals(status)) continue;
            if ("FULL".equals(status))
              throw new BusinessException(TrafficErrorCode.QUEUE_CAPACITY_EXCEEDED);
            if (!"OK".equals(status) || result.size() != 4) throw unavailable();
            String token = result.get(1).toString();
            QueueTokenPayload payload =
                token.equals(encoded) ? candidate : codec.decodeAndValidate(token);
            return response(
                token,
                payload,
                ((Number) result.get(2)).longValue(),
                ((Number) result.get(3)).longValue());
          }
          throw unavailable();
        });
  }

  public QueueStatusResponseDto getStatus(Long gameId) {
    requireGame(gameId);
    return withRedis(
        () -> {
          refresh(gameId);
          long active = activePermits(gameId), waiting = waitingPermits(gameId);
          int max = properties.getMaxConcurrentPerGame();
          long position = active < max && waiting == 0 ? 0 : waiting + 1;
          return new QueueStatusResponseDto(
              gameId,
              active,
              max,
              Math.max(0, max - active),
              position,
              estimateWaitSeconds(position, max),
              properties.getQueueTokenHeader());
        });
  }

  public QueueTokenPayload verifyActiveSession(Long userId, String token) {
    requireUser(userId);
    QueueTokenPayload payload = codec.decodeAndValidate(token);
    if (!payload.userId().equals(userId))
      throw new BusinessException(TrafficErrorCode.QUEUE_TOKEN_INVALID);
    return withRedis(
        () -> {
          refresh(payload.gameId());
          String state =
              redis.execute(
                  VERIFY,
                  List.of(
                      TOKEN_PREFIX + payload.jti(),
                      userKey(userId, payload.gameId()),
                      ACTIVE_PREFIX + payload.gameId(),
                      WAITING_PREFIX + payload.gameId()),
                  token,
                  payload.jti(),
                  String.valueOf(userId),
                  String.valueOf(payload.gameId()),
                  String.valueOf(payload.expiresAtEpochSeconds()),
                  String.valueOf(Instant.now(clock).getEpochSecond()));
          if (state == null) throw unavailable();
          switch (state) {
            case "ACTIVE":
              return payload;
            case "WAITING":
              throw new BusinessException(TrafficErrorCode.QUEUE_REQUIRED);
            case "MISSING":
              throw new BusinessException(TrafficErrorCode.QUEUE_TOKEN_REUSED);
            case "INVALID":
              throw new BusinessException(TrafficErrorCode.QUEUE_TOKEN_INVALID);
            default:
              throw new BusinessException(TrafficErrorCode.QUEUE_TOKEN_EXPIRED);
          }
        });
  }

  public QueueTokenPayload consumeToken(Long userId, String token) {
    return verifyActiveSession(userId, token);
  }

  public void releaseSession(Long userId, Long gameId) {
    releaseSession(userId, gameId, null);
  }

  public void releaseSession(Long userId, Long gameId, String expectedToken) {
    requireUser(userId);
    requireGame(gameId);
    if (expectedToken != null && existingPayload(expectedToken, userId, gameId) == null) return;
    withRedis(
        () -> {
          String token =
              expectedToken != null
                  ? expectedToken
                  : redis.opsForValue().get(userKey(userId, gameId));
          if (token != null) {
            QueueTokenPayload payload = existingPayload(token, userId, gameId);
            String jti = payload == null ? "" : payload.jti();
            Long released =
                redis.execute(
                    RELEASE,
                    List.of(
                        userKey(userId, gameId),
                        TOKEN_PREFIX + jti,
                        ACTIVE_PREFIX + gameId,
                        WAITING_PREFIX + gameId),
                    token,
                    jti);
            if (released == null) throw unavailable();
          }
          refresh(gameId);
          return null;
        });
  }

  public long activePermits(Long gameId) {
    return withRedis(
        () -> {
          Long count = redis.opsForZSet().zCard(ACTIVE_PREFIX + gameId);
          return count == null ? 0L : count;
        });
  }

  public long waitingPermits(Long gameId) {
    return withRedis(
        () -> {
          Long count = redis.opsForZSet().zCard(WAITING_PREFIX + gameId);
          return count == null ? 0L : count;
        });
  }

  private void refresh(Long gameId) {
    Long promoted =
        redis.execute(
            PROMOTE,
            List.of(ACTIVE_PREFIX + gameId, WAITING_PREFIX + gameId),
            String.valueOf(Instant.now(clock).getEpochSecond()),
            String.valueOf(properties.getMaxConcurrentPerGame()),
            TOKEN_PREFIX,
            String.valueOf(gameId),
            String.valueOf(properties.getQueueTokenTtlSeconds()));
    if (promoted == null) throw unavailable();
  }

  private QueueTokenPayload existingPayload(String token, Long user, Long game) {
    if (token == null) return null;
    try {
      var payload = codec.decodeAndValidate(token);
      return payload.userId().equals(user) && payload.gameId().equals(game) ? payload : null;
    } catch (BusinessException invalid) {
      return null;
    }
  }

  private QueueTokenResponseDto response(
      String token, QueueTokenPayload payload, long active, long position) {
    return new QueueTokenResponseDto(
        token,
        payload.gameId(),
        OffsetDateTime.ofInstant(
            Instant.ofEpochSecond(payload.expiresAtEpochSeconds()), ZoneOffset.UTC),
        active,
        properties.getMaxConcurrentPerGame(),
        position,
        estimateWaitSeconds(position, properties.getMaxConcurrentPerGame()),
        properties.getQueueTokenHeader());
  }

  private long estimateWaitSeconds(long position, int max) {
    return position <= 0
        ? 0
        : ((position - 1) / Math.max(1, max) + 1)
            * Math.max(1, properties.getQueueTokenTtlSeconds() / 2);
  }

  private String userKey(Long user, Long game) {
    return USER_PREFIX + game + ":" + user;
  }

  private void requireUser(Long user) {
    if (user == null || user <= 0) throw new BusinessException(CommonErrorCode.UNAUTHORIZED);
  }

  private void requireGame(Long game) {
    if (game == null || game <= 0) throw new BusinessException(CommonErrorCode.INVALID_REQUEST);
  }

  private BusinessException unavailable() {
    return new BusinessException(TrafficErrorCode.QUEUE_UNAVAILABLE);
  }

  private <T> T withRedis(Supplier<T> action) {
    try {
      return action.get();
    } catch (DataAccessException failure) {
      throw unavailable();
    }
  }
}

package com.ticketwar.backend.traffic.service;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import com.ticketwar.backend.global.exception.BusinessException;
import com.ticketwar.backend.global.exception.CommonErrorCode;
import com.ticketwar.backend.traffic.config.TrafficGuardProperties;
import com.ticketwar.backend.traffic.exception.TrafficErrorCode;
import java.time.*;
import java.util.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.RedisConnectionFailureException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.data.redis.core.ZSetOperations;
import org.springframework.data.redis.core.script.RedisScript;

class QueueTokenServiceTest {
  private final StringRedisTemplate redis = mock(StringRedisTemplate.class);
  private final ValueOperations<String, String> values = mock(ValueOperations.class);
  private final ZSetOperations<String, String> sets = mock(ZSetOperations.class);
  private final Clock clock = Clock.fixed(Instant.parse("2026-07-01T00:00:00Z"), ZoneOffset.UTC);
  private QueueTokenCodec codec;
  private QueueTokenService service;
  private String verifyState = "ACTIVE";
  private String admitState = "OK";
  private int retries;

  @BeforeEach
  void setup() {
    var properties = new TrafficGuardProperties();
    properties.setQueueTokenSecret("queue-unit-test-secret-which-is-not-a-real-key");
    properties.setMaxConcurrentPerGame(3);
    properties.setQueueTokenTtlSeconds(600);
    codec = new QueueTokenCodec(properties, clock);
    service = new QueueTokenService(redis, properties, codec, clock);
    lenient().when(redis.opsForValue()).thenReturn(values);
    lenient().when(redis.opsForZSet()).thenReturn(sets);
    lenient()
        .when(redis.execute(any(RedisScript.class), anyList(), any(Object[].class)))
        .thenAnswer(
            i -> {
              RedisScript<?> script = i.getArgument(0);
              if (script.getResultType() == Long.class) return 1L;
              if (script.getResultType() == String.class) return verifyState;
              Object[] args = (Object[]) i.getRawArguments()[2];
              if (retries-- > 0) return List.of("RETRY");
              if (!"OK".equals(admitState)) return List.of(admitState);
              String existing = args[0].toString();
              return List.of(
                  "OK",
                  existing.isEmpty() || existing.equals("malformed") ? args[2] : existing,
                  1L,
                  0L);
            });
  }

  private String token(long user, long game) {
    return codec.encode(
        new QueueTokenPayload(
            "existing", user, game, Instant.now(clock).plusSeconds(300).getEpochSecond(), "v2"));
  }

  @Test
  void invalidIdentityNeverTouchesRedis() {
    assertThatThrownBy(() -> service.issueToken(null, 1L))
        .isInstanceOfSatisfying(
            BusinessException.class,
            e -> assertThat(e.getErrorCode()).isEqualTo(CommonErrorCode.UNAUTHORIZED));
    assertThatThrownBy(() -> service.issueToken(1L, 0L)).isInstanceOf(BusinessException.class);
    verifyNoInteractions(redis);
  }

  @Test
  void repeatedIssueKeepsOriginalTokenAndDeadline() {
    String existing = token(1, 2);
    when(values.get("traffic:queue:user:2:1")).thenReturn(existing);
    var result = service.issueToken(1L, 2L);
    assertThat(result.queueToken()).isEqualTo(existing);
    assertThat(result.expiresAt().toInstant()).isEqualTo(Instant.now(clock).plusSeconds(300));
  }

  @Test
  void malformedPointerCanBeReplaced() {
    when(values.get(anyString())).thenReturn("malformed");
    assertThat(codec.decodeAndValidate(service.issueToken(1L, 2L).queueToken()).userId())
        .isEqualTo(1L);
  }

  @Test
  void competingIssueRetriesCompareAndSet() {
    retries = 2;
    var result = service.issueToken(1L, 2L);
    assertThat(result.queuePosition()).isZero();
    assertThat(result.expiresAt().toInstant()).isEqualTo(Instant.now(clock).plusSeconds(600));
  }

  @Test
  void retryBudgetFailsClosed() {
    retries = 100;
    assertThatThrownBy(() -> service.issueToken(1L, 2L))
        .isInstanceOfSatisfying(
            BusinessException.class,
            e -> assertThat(e.getErrorCode()).isEqualTo(TrafficErrorCode.QUEUE_UNAVAILABLE));
  }

  @Test
  void capacityResultIsNotTreatedAsRedisFailure() {
    admitState = "FULL";
    assertThatThrownBy(() -> service.issueToken(1L, 2L))
        .isInstanceOfSatisfying(
            BusinessException.class,
            e -> assertThat(e.getErrorCode()).isEqualTo(TrafficErrorCode.QUEUE_CAPACITY_EXCEEDED));
  }

  @Test
  void waitingTokenCannotAuthorizeSeatSelection() {
    verifyState = "WAITING";
    assertThatThrownBy(() -> service.verifyActiveSession(1L, token(1, 2)))
        .isInstanceOfSatisfying(
            BusinessException.class,
            e -> assertThat(e.getErrorCode()).isEqualTo(TrafficErrorCode.QUEUE_REQUIRED));
  }

  @Test
  void wrongOwnerIsRejectedBeforeRedisLookup() {
    assertThatThrownBy(() -> service.verifyActiveSession(2L, token(1, 2)))
        .isInstanceOfSatisfying(
            BusinessException.class,
            e -> assertThat(e.getErrorCode()).isEqualTo(TrafficErrorCode.QUEUE_TOKEN_INVALID));
    verifyNoInteractions(redis);
  }

  @Test
  void invalidBindingsAndMissingSessionsAreRejected() {
    verifyState = "INVALID";
    assertThatThrownBy(() -> service.verifyActiveSession(1L, token(1, 2)))
        .isInstanceOf(BusinessException.class);
    verifyState = "MISSING";
    assertThatThrownBy(() -> service.verifyActiveSession(1L, token(1, 2)))
        .isInstanceOfSatisfying(
            BusinessException.class,
            e -> assertThat(e.getErrorCode()).isEqualTo(TrafficErrorCode.QUEUE_TOKEN_REUSED));
  }

  @Test
  void activeSessionIsReusableUntilItsFixedExpiry() {
    assertThat(service.consumeToken(1L, token(1, 2)).jti()).isEqualTo("existing");
    assertThat(service.verifyActiveSession(1L, token(1, 2)).jti()).isEqualTo("existing");
  }

  @Test
  void redisOutageReturnsRetryableUnavailableNotAnAdmission() {
    when(redis.execute(any(RedisScript.class), anyList(), any(Object[].class)))
        .thenThrow(new RedisConnectionFailureException("unavailable"));
    assertThatThrownBy(() -> service.issueToken(1L, 2L))
        .isInstanceOfSatisfying(
            BusinessException.class,
            e -> assertThat(e.getErrorCode()).isEqualTo(TrafficErrorCode.QUEUE_UNAVAILABLE));
    assertThatThrownBy(() -> service.getStatus(2L))
        .isInstanceOfSatisfying(
            BusinessException.class,
            e -> assertThat(e.getErrorCode().getHttpStatus().value()).isEqualTo(503));
    assertThatThrownBy(() -> service.releaseSession(1L, 2L)).isInstanceOf(BusinessException.class);
  }

  @Test
  void releaseUsesCompareAndDeleteRatherThanDeletingUserPointer() {
    String existing = token(1, 2);
    when(values.get(anyString())).thenReturn(existing);
    service.releaseSession(1L, 2L);
    verify(redis, never()).delete(anyString());
  }

  @Test
  void statusReportsWaitingWhenPromotionIsNotComplete() {
    when(sets.zCard("traffic:queue:game:active:2")).thenReturn(1L);
    when(sets.zCard("traffic:queue:game:waiting:2")).thenReturn(2L);
    assertThat(service.getStatus(2L).queuePosition()).isEqualTo(3);
  }
}

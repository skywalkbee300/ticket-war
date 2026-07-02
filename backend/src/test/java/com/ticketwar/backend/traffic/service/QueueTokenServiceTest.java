package com.ticketwar.backend.traffic.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ticketwar.backend.global.exception.BusinessException;
import com.ticketwar.backend.global.exception.CommonErrorCode;
import com.ticketwar.backend.traffic.config.TrafficGuardProperties;
import com.ticketwar.backend.traffic.dto.QueueStatusResponseDto;
import com.ticketwar.backend.traffic.dto.QueueTokenResponseDto;
import com.ticketwar.backend.traffic.exception.TrafficErrorCode;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Collections;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.data.redis.core.ZSetOperations;

@ExtendWith(MockitoExtension.class)
class QueueTokenServiceTest {

  private static final Clock FIXED_CLOCK =
      Clock.fixed(Instant.parse("2026-07-01T00:00:00Z"), ZoneOffset.UTC);

  @Mock private StringRedisTemplate redisTemplate;
  @Mock private ValueOperations<String, String> valueOperations;
  @Mock private ZSetOperations<String, String> zSetOperations;
  @Mock private QueueTokenCodec queueTokenCodec;

  private QueueTokenService service;

  @BeforeEach
  void setUp() {
    TrafficGuardProperties properties = new TrafficGuardProperties();
    properties.setQueueTokenTtlSeconds(30);
    properties.setMaxConcurrentPerGame(300);
    properties.setQueueTokenHeader("X-Queue-Token");

    Mockito.lenient().when(redisTemplate.opsForValue()).thenReturn(valueOperations);
    Mockito.lenient().when(redisTemplate.opsForZSet()).thenReturn(zSetOperations);
    Mockito.lenient()
        .when(zSetOperations.range(anyString(), anyLong(), anyLong()))
        .thenReturn(Collections.emptySet());
    Mockito.lenient()
        .when(zSetOperations.rangeByScore(anyString(), anyDouble(), anyDouble()))
        .thenReturn(Collections.emptySet());
    Mockito.lenient().when(zSetOperations.zCard(anyString())).thenReturn(0L);
    Mockito.lenient().when(redisTemplate.hasKey(anyString())).thenReturn(false);
    Mockito.lenient().when(redisTemplate.delete(anyString())).thenReturn(true);
    Mockito.lenient().when(valueOperations.increment(anyString())).thenReturn(1L);

    service = new QueueTokenService(redisTemplate, properties, queueTokenCodec, FIXED_CLOCK);
  }

  @Test
  void issueToken_shouldThrowUnauthorized_whenUserIdIsNull() {
    BusinessException exception =
        assertThrows(BusinessException.class, () -> service.issueToken(null, 1L));

    assertEquals(CommonErrorCode.UNAUTHORIZED, exception.getErrorCode());
  }

  @Test
  void issueToken_shouldThrowInvalidRequest_whenGameIdInvalid() {
    BusinessException exception =
        assertThrows(BusinessException.class, () -> service.issueToken(1L, 0L));

    assertEquals(CommonErrorCode.INVALID_REQUEST, exception.getErrorCode());
  }

  @Test
  void issueToken_shouldReuseExistingActiveToken_whenStillValid() {
    Long userId = 7L;
    Long gameId = 3L;
    String existingToken = "existing-token";
    QueueTokenPayload payload =
        new QueueTokenPayload(
            "jti-existing",
            userId,
            gameId,
            Instant.now(FIXED_CLOCK).plusSeconds(20).getEpochSecond(),
            "v2");

    when(valueOperations.get("traffic:queue:user:3:7")).thenReturn(existingToken);
    when(queueTokenCodec.decodeAndValidate(existingToken)).thenReturn(payload);
    when(redisTemplate.hasKey("traffic:queue:token:jti-existing")).thenReturn(true);
    when(zSetOperations.score("traffic:queue:game:active:3", "jti-existing")).thenReturn(1D);
    when(zSetOperations.zCard("traffic:queue:game:active:3")).thenReturn(5L);

    QueueTokenResponseDto response = service.issueToken(userId, gameId);

    assertEquals(existingToken, response.queueToken());
    assertEquals(0L, response.queuePosition());
    assertEquals(0L, response.estimatedWaitSeconds());
    verify(valueOperations, never()).set(anyString(), anyString(), any(Duration.class));
  }

  @Test
  void issueToken_shouldIssueNewToken_whenExistingTokenIsMalformed() {
    when(valueOperations.get("traffic:queue:user:3:7")).thenReturn("malformed-token");
    when(queueTokenCodec.decodeAndValidate("malformed-token"))
        .thenThrow(new BusinessException(TrafficErrorCode.QUEUE_TOKEN_INVALID));
    when(zSetOperations.zCard("traffic:queue:game:active:3")).thenReturn(0L, 1L);
    when(zSetOperations.zCard("traffic:queue:game:waiting:3")).thenReturn(0L);
    when(queueTokenCodec.encode(any(QueueTokenPayload.class))).thenReturn("fresh-token");

    QueueTokenResponseDto response = service.issueToken(7L, 3L);

    assertEquals("fresh-token", response.queueToken());
    verify(redisTemplate).delete("traffic:queue:user:3:7");
  }

  @Test
  void issueToken_shouldCreateActiveToken_whenSlotsAvailable() {
    when(valueOperations.get("traffic:queue:user:3:7")).thenReturn(null);
    when(zSetOperations.zCard("traffic:queue:game:active:3")).thenReturn(10L, 11L);
    when(zSetOperations.zCard("traffic:queue:game:waiting:3")).thenReturn(0L);
    when(queueTokenCodec.encode(any(QueueTokenPayload.class))).thenReturn("encoded-token");

    QueueTokenResponseDto response = service.issueToken(7L, 3L);

    assertEquals("encoded-token", response.queueToken());
    assertEquals(11L, response.activePermits());
    assertEquals(0L, response.queuePosition());
    assertEquals(0L, response.estimatedWaitSeconds());
    assertNotNull(response.expiresAt());
    verify(zSetOperations).add(eq("traffic:queue:game:active:3"), anyString(), anyDouble());
  }

  @Test
  void issueToken_shouldIssueWaitingToken_whenActiveSlotsFull() {
    when(valueOperations.get("traffic:queue:user:3:7")).thenReturn(null);
    when(zSetOperations.zCard("traffic:queue:game:active:3")).thenReturn(300L, 300L);
    when(zSetOperations.zCard("traffic:queue:game:waiting:3")).thenReturn(5L);
    when(queueTokenCodec.encode(any(QueueTokenPayload.class))).thenReturn("queued-token");
    when(valueOperations.increment("traffic:queue:game:waiting:seq:3")).thenReturn(200L);
    when(zSetOperations.rank(eq("traffic:queue:game:waiting:3"), anyString())).thenReturn(5L);

    QueueTokenResponseDto response = service.issueToken(7L, 3L);

    assertEquals("queued-token", response.queueToken());
    assertEquals(6L, response.queuePosition());
    assertEquals(true, response.estimatedWaitSeconds() > 0);
    verify(zSetOperations).add(eq("traffic:queue:game:waiting:3"), anyString(), eq(200D));
  }

  @Test
  void issueToken_shouldThrowCapacityExceeded_whenWaitingTooLarge() {
    when(valueOperations.get("traffic:queue:user:3:7")).thenReturn(null);
    when(zSetOperations.zCard("traffic:queue:game:active:3")).thenReturn(300L);
    when(zSetOperations.zCard("traffic:queue:game:waiting:3")).thenReturn(6000L);

    BusinessException exception =
        assertThrows(BusinessException.class, () -> service.issueToken(7L, 3L));

    assertEquals(TrafficErrorCode.QUEUE_CAPACITY_EXCEEDED, exception.getErrorCode());
  }

  @Test
  void verifyActiveSession_shouldThrowQueueRequired_whenTokenStillWaiting() {
    QueueTokenPayload payload =
        new QueueTokenPayload(
            "jti-1", 7L, 3L, Instant.now(FIXED_CLOCK).plusSeconds(30).getEpochSecond(), "v2");
    when(queueTokenCodec.decodeAndValidate("token")).thenReturn(payload);
    when(valueOperations.get("traffic:queue:token:jti-1"))
        .thenReturn("7:3:" + payload.expiresAtEpochSeconds());
    when(zSetOperations.score("traffic:queue:game:active:3", "jti-1")).thenReturn(null);
    when(zSetOperations.score("traffic:queue:game:waiting:3", "jti-1")).thenReturn(1D);

    BusinessException exception =
        assertThrows(BusinessException.class, () -> service.verifyActiveSession(7L, "token"));

    assertEquals(TrafficErrorCode.QUEUE_REQUIRED, exception.getErrorCode());
  }

  @Test
  void verifyActiveSession_shouldKeepSession_whenActiveTokenValid() {
    QueueTokenPayload payload =
        new QueueTokenPayload(
            "jti-1", 7L, 3L, Instant.now(FIXED_CLOCK).plusSeconds(30).getEpochSecond(), "v2");
    when(queueTokenCodec.decodeAndValidate("token")).thenReturn(payload);
    when(valueOperations.get("traffic:queue:token:jti-1"))
        .thenReturn("7:3:" + payload.expiresAtEpochSeconds());
    when(zSetOperations.score("traffic:queue:game:active:3", "jti-1")).thenReturn(1D);
    QueueTokenPayload result = service.verifyActiveSession(7L, "token");

    assertEquals(payload, result);
    verify(redisTemplate, never()).delete("traffic:queue:user:3:7");
    verify(zSetOperations, never()).remove("traffic:queue:game:active:3", "jti-1");
  }

  @Test
  void verifyActiveSession_shouldThrowReused_whenTokenValueMissing() {
    QueueTokenPayload payload =
        new QueueTokenPayload(
            "jti-1", 7L, 3L, Instant.now(FIXED_CLOCK).plusSeconds(30).getEpochSecond(), "v2");
    when(queueTokenCodec.decodeAndValidate("token")).thenReturn(payload);
    when(valueOperations.get("traffic:queue:token:jti-1")).thenReturn(null);

    BusinessException exception =
        assertThrows(BusinessException.class, () -> service.verifyActiveSession(7L, "token"));

    assertEquals(TrafficErrorCode.QUEUE_TOKEN_REUSED, exception.getErrorCode());
  }

  @Test
  void verifyActiveSession_shouldThrowInvalid_whenBindingMalformed() {
    QueueTokenPayload payload =
        new QueueTokenPayload(
            "jti-1", 7L, 3L, Instant.now(FIXED_CLOCK).plusSeconds(30).getEpochSecond(), "v2");
    when(queueTokenCodec.decodeAndValidate("token")).thenReturn(payload);
    when(valueOperations.get("traffic:queue:token:jti-1")).thenReturn("malformed-binding");

    BusinessException exception =
        assertThrows(BusinessException.class, () -> service.verifyActiveSession(7L, "token"));

    assertEquals(TrafficErrorCode.QUEUE_TOKEN_INVALID, exception.getErrorCode());
  }

  @Test
  void verifyActiveSession_shouldThrowExpired_whenActiveMembershipMissing() {
    QueueTokenPayload payload =
        new QueueTokenPayload(
            "jti-1", 7L, 3L, Instant.now(FIXED_CLOCK).plusSeconds(30).getEpochSecond(), "v2");
    when(queueTokenCodec.decodeAndValidate("token")).thenReturn(payload);
    when(valueOperations.get("traffic:queue:token:jti-1"))
        .thenReturn("7:3:" + payload.expiresAtEpochSeconds());
    when(zSetOperations.score("traffic:queue:game:active:3", "jti-1")).thenReturn(null);
    when(zSetOperations.score("traffic:queue:game:waiting:3", "jti-1")).thenReturn(null);

    BusinessException exception =
        assertThrows(BusinessException.class, () -> service.verifyActiveSession(7L, "token"));

    assertEquals(TrafficErrorCode.QUEUE_TOKEN_EXPIRED, exception.getErrorCode());
  }

  @Test
  void releaseSession_shouldRemoveActiveSessionAndPromoteWaitingTokens() {
    QueueTokenPayload payload =
        new QueueTokenPayload(
            "jti-1", 7L, 3L, Instant.now(FIXED_CLOCK).plusSeconds(30).getEpochSecond(), "v2");
    when(valueOperations.get("traffic:queue:user:3:7")).thenReturn("token");
    when(queueTokenCodec.decodeAndValidate("token")).thenReturn(payload);
    when(zSetOperations.range("traffic:queue:game:waiting:3", 0, 0))
        .thenReturn(Collections.emptySet());

    service.releaseSession(7L, 3L);

    verify(redisTemplate).delete("traffic:queue:token:jti-1");
    verify(redisTemplate).delete("traffic:queue:user:3:7");
    verify(zSetOperations).remove("traffic:queue:game:active:3", "jti-1");
  }

  @Test
  void getStatus_shouldThrowInvalidRequest_whenGameIdInvalid() {
    BusinessException exception =
        assertThrows(BusinessException.class, () -> service.getStatus(0L));

    assertEquals(CommonErrorCode.INVALID_REQUEST, exception.getErrorCode());
  }

  @Test
  void getStatus_shouldReturnImmediateEntry_whenSlotsAvailable() {
    when(zSetOperations.zCard("traffic:queue:game:active:3")).thenReturn(120L);
    when(zSetOperations.zCard("traffic:queue:game:waiting:3")).thenReturn(7L);

    QueueStatusResponseDto status = service.getStatus(3L);

    assertEquals(3L, status.gameId());
    assertEquals(120L, status.activePermits());
    assertEquals(180L, status.availablePermits());
    assertEquals(0L, status.queuePosition());
    assertEquals(0L, status.estimatedWaitSeconds());
  }

  @Test
  void getStatus_shouldCleanupExpiredActiveTokenArtifacts() {
    long expiredAt = Instant.now(FIXED_CLOCK).minusSeconds(1).getEpochSecond();
    when(zSetOperations.rangeByScore(eq("traffic:queue:game:active:3"), anyDouble(), anyDouble()))
        .thenReturn(Set.of("expired-jti"));
    when(valueOperations.get("traffic:queue:token:expired-jti")).thenReturn("7:3:" + expiredAt);
    when(zSetOperations.zCard("traffic:queue:game:active:3")).thenReturn(0L);
    when(zSetOperations.zCard("traffic:queue:game:waiting:3")).thenReturn(0L);

    QueueStatusResponseDto status = service.getStatus(3L);

    assertEquals(0L, status.activePermits());
    verify(redisTemplate).delete("traffic:queue:token:expired-jti");
    verify(redisTemplate).delete("traffic:queue:user:3:7");
    verify(zSetOperations).remove("traffic:queue:game:active:3", "expired-jti");
  }

  @Test
  void getStatus_shouldReturnRealQueuePosition_whenSlotsFull() {
    when(zSetOperations.zCard("traffic:queue:game:active:3")).thenReturn(300L);
    when(zSetOperations.zCard("traffic:queue:game:waiting:3")).thenReturn(12L);

    QueueStatusResponseDto status = service.getStatus(3L);

    assertEquals(13L, status.queuePosition());
    assertEquals(true, status.estimatedWaitSeconds() > 0);
  }
}

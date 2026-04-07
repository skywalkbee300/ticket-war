package com.ticketwar.backend.traffic.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ticketwar.backend.global.exception.BusinessException;
import com.ticketwar.backend.global.exception.CommonErrorCode;
import com.ticketwar.backend.traffic.config.TrafficGuardProperties;
import com.ticketwar.backend.traffic.dto.QueueStatusResponseDto;
import com.ticketwar.backend.traffic.dto.QueueTokenResponseDto;
import com.ticketwar.backend.traffic.exception.TrafficErrorCode;
import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.data.redis.core.ZSetOperations;

@ExtendWith(MockitoExtension.class)
class QueueTokenServiceTest {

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

    service = new QueueTokenService(redisTemplate, properties, queueTokenCodec);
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
  void issueToken_shouldReuseExistingToken_whenItIsStillActive() {
    Long userId = 7L;
    Long gameId = 3L;
    String existingToken = "existing-token";
    QueueTokenPayload payload =
        new QueueTokenPayload(
            "jti-existing", userId, gameId, Instant.now().plusSeconds(10).getEpochSecond(), "v1");

    when(valueOperations.get("traffic:queue:user:3:7")).thenReturn(existingToken);
    when(queueTokenCodec.decodeAndValidate(existingToken)).thenReturn(payload);
    when(redisTemplate.hasKey("traffic:queue:token:jti-existing")).thenReturn(true);
    when(zSetOperations.zCard("traffic:queue:game:3")).thenReturn(5L);

    QueueTokenResponseDto response = service.issueToken(userId, gameId);

    assertEquals(existingToken, response.queueToken());
    assertEquals(5L, response.activePermits());
    assertEquals(0L, response.queuePosition());
    assertEquals(0L, response.estimatedWaitSeconds());
    assertEquals("X-Queue-Token", response.tokenHeaderName());
    verify(valueOperations, never()).set(anyString(), anyString(), any(Duration.class));
  }

  @Test
  void issueToken_shouldCreateNewToken_whenNoExistingToken() {
    Long userId = 7L;
    Long gameId = 3L;

    when(valueOperations.get("traffic:queue:user:3:7")).thenReturn(null);
    when(zSetOperations.zCard("traffic:queue:game:3")).thenReturn(0L, 1L);
    when(queueTokenCodec.encode(any(QueueTokenPayload.class))).thenReturn("encoded-token");

    QueueTokenResponseDto response = service.issueToken(userId, gameId);

    assertEquals("encoded-token", response.queueToken());
    assertEquals(1L, response.activePermits());
    assertEquals(300, response.maxConcurrentPermits());
    assertEquals(0L, response.queuePosition());
    assertEquals(0L, response.estimatedWaitSeconds());
    assertNotNull(response.expiresAt());

    verify(valueOperations, times(2)).set(anyString(), anyString(), eq(Duration.ofSeconds(30)));
    verify(zSetOperations).add(eq("traffic:queue:game:3"), anyString(), anyDouble());
    verify(redisTemplate).expire("traffic:queue:game:3", Duration.ofSeconds(60));
  }

  @Test
  void issueToken_shouldThrowCapacityExceeded_whenActivePermitsReachedLimit() {
    when(valueOperations.get("traffic:queue:user:3:7")).thenReturn(null);
    when(zSetOperations.zCard("traffic:queue:game:3")).thenReturn(300L);

    BusinessException exception =
        assertThrows(BusinessException.class, () -> service.issueToken(7L, 3L));

    assertEquals(TrafficErrorCode.QUEUE_CAPACITY_EXCEEDED, exception.getErrorCode());
    verify(queueTokenCodec, never()).encode(any(QueueTokenPayload.class));
  }

  @Test
  void consumeToken_shouldThrowUnauthorized_whenUserIdNull() {
    BusinessException exception =
        assertThrows(BusinessException.class, () -> service.consumeToken(null, "token"));

    assertEquals(CommonErrorCode.UNAUTHORIZED, exception.getErrorCode());
  }

  @Test
  void consumeToken_shouldThrowInvalid_whenTokenOwnerMismatch() {
    QueueTokenPayload payload =
        new QueueTokenPayload(
            "jti-1", 99L, 3L, Instant.now().plusSeconds(30).getEpochSecond(), "v1");
    when(queueTokenCodec.decodeAndValidate("token")).thenReturn(payload);

    BusinessException exception =
        assertThrows(BusinessException.class, () -> service.consumeToken(7L, "token"));

    assertEquals(TrafficErrorCode.QUEUE_TOKEN_INVALID, exception.getErrorCode());
  }

  @Test
  void consumeToken_shouldThrowReused_whenTokenValueMissingInRedis() {
    QueueTokenPayload payload =
        new QueueTokenPayload(
            "jti-1", 7L, 3L, Instant.now().plusSeconds(30).getEpochSecond(), "v1");
    when(queueTokenCodec.decodeAndValidate("token")).thenReturn(payload);
    when(valueOperations.get("traffic:queue:token:jti-1")).thenReturn(null);

    BusinessException exception =
        assertThrows(BusinessException.class, () -> service.consumeToken(7L, "token"));

    assertEquals(TrafficErrorCode.QUEUE_TOKEN_REUSED, exception.getErrorCode());
  }

  @Test
  void consumeToken_shouldThrowInvalid_whenTokenBindingMismatch() {
    QueueTokenPayload payload =
        new QueueTokenPayload(
            "jti-1", 7L, 3L, Instant.now().plusSeconds(30).getEpochSecond(), "v1");
    when(queueTokenCodec.decodeAndValidate("token")).thenReturn(payload);
    when(valueOperations.get("traffic:queue:token:jti-1")).thenReturn("1:3");

    BusinessException exception =
        assertThrows(BusinessException.class, () -> service.consumeToken(7L, "token"));

    assertEquals(TrafficErrorCode.QUEUE_TOKEN_INVALID, exception.getErrorCode());
  }

  @Test
  void consumeToken_shouldThrowReused_whenDeleteFails() {
    QueueTokenPayload payload =
        new QueueTokenPayload(
            "jti-1", 7L, 3L, Instant.now().plusSeconds(30).getEpochSecond(), "v1");
    when(queueTokenCodec.decodeAndValidate("token")).thenReturn(payload);
    when(valueOperations.get("traffic:queue:token:jti-1")).thenReturn("7:3");
    when(redisTemplate.delete("traffic:queue:token:jti-1")).thenReturn(false);

    BusinessException exception =
        assertThrows(BusinessException.class, () -> service.consumeToken(7L, "token"));

    assertEquals(TrafficErrorCode.QUEUE_TOKEN_REUSED, exception.getErrorCode());
  }

  @Test
  void consumeToken_shouldDeleteRelatedKeys_whenValid() {
    QueueTokenPayload payload =
        new QueueTokenPayload(
            "jti-1", 7L, 3L, Instant.now().plusSeconds(30).getEpochSecond(), "v1");
    when(queueTokenCodec.decodeAndValidate("token")).thenReturn(payload);
    when(valueOperations.get("traffic:queue:token:jti-1")).thenReturn("7:3");
    when(redisTemplate.delete("traffic:queue:token:jti-1")).thenReturn(true);

    QueueTokenPayload result = service.consumeToken(7L, "token");

    assertEquals(payload, result);
    verify(redisTemplate).delete("traffic:queue:user:3:7");
    verify(zSetOperations).remove("traffic:queue:game:3", "jti-1");
  }

  @Test
  void issueToken_shouldDeleteStaleUserToken_andCreateNewOne() {
    Long userId = 7L;
    Long gameId = 3L;
    String existingToken = "stale-token";
    QueueTokenPayload payload =
        new QueueTokenPayload(
            "jti-stale", userId, gameId, Instant.now().plusSeconds(10).getEpochSecond(), "v1");

    when(valueOperations.get("traffic:queue:user:3:7")).thenReturn(existingToken);
    when(queueTokenCodec.decodeAndValidate(existingToken)).thenReturn(payload);
    when(redisTemplate.hasKey("traffic:queue:token:jti-stale")).thenReturn(false);
    when(zSetOperations.zCard("traffic:queue:game:3")).thenReturn(1L, 2L);
    when(queueTokenCodec.encode(any(QueueTokenPayload.class))).thenReturn("new-token");

    QueueTokenResponseDto response = service.issueToken(userId, gameId);

    assertEquals("new-token", response.queueToken());
    verify(redisTemplate).delete("traffic:queue:user:3:7");
    verify(valueOperations, times(2)).set(anyString(), anyString(), eq(Duration.ofSeconds(30)));
  }

  @Test
  void activePermits_shouldReturnZero_whenRedisReturnsNull() {
    when(zSetOperations.zCard("traffic:queue:game:3")).thenReturn(null);

    long permits = service.activePermits(3L);

    assertEquals(0L, permits);
  }

  @Test
  void getStatus_shouldReturnQueueStatus() {
    when(zSetOperations.zCard("traffic:queue:game:3")).thenReturn(20L);

    QueueStatusResponseDto status = service.getStatus(3L);

    assertEquals(3L, status.gameId());
    assertEquals(20L, status.activePermits());
    assertEquals(300, status.maxConcurrentPermits());
    assertEquals(280L, status.availablePermits());
    assertEquals(0L, status.queuePosition());
    assertEquals(0L, status.estimatedWaitSeconds());
  }

  @Test
  void getStatus_shouldThrowInvalidRequest_whenGameIdInvalid() {
    BusinessException exception =
        assertThrows(BusinessException.class, () -> service.getStatus(0L));

    assertEquals(CommonErrorCode.INVALID_REQUEST, exception.getErrorCode());
  }

  @Test
  void issueToken_shouldPersistTokenAndUserBinding() {
    Long userId = 7L;
    Long gameId = 3L;
    when(valueOperations.get("traffic:queue:user:3:7")).thenReturn(null);
    when(zSetOperations.zCard("traffic:queue:game:3")).thenReturn(0L, 1L);
    when(queueTokenCodec.encode(any(QueueTokenPayload.class))).thenReturn("encoded-token");

    service.issueToken(userId, gameId);

    ArgumentCaptor<String> keyCaptor = ArgumentCaptor.forClass(String.class);
    ArgumentCaptor<String> valueCaptor = ArgumentCaptor.forClass(String.class);
    verify(valueOperations, times(2))
        .set(keyCaptor.capture(), valueCaptor.capture(), eq(Duration.ofSeconds(30)));

    assertEquals(
        true,
        keyCaptor.getAllValues().stream().anyMatch(key -> key.startsWith("traffic:queue:token:")));
    assertEquals(
        true,
        keyCaptor.getAllValues().stream().anyMatch(key -> key.equals("traffic:queue:user:3:7")));
    assertEquals(true, valueCaptor.getAllValues().stream().anyMatch(value -> value.equals("7:3")));
    assertEquals(
        true, valueCaptor.getAllValues().stream().anyMatch(value -> value.equals("encoded-token")));
  }
}

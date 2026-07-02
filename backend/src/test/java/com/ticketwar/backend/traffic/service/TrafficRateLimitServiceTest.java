package com.ticketwar.backend.traffic.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ticketwar.backend.global.exception.BusinessException;
import com.ticketwar.backend.traffic.config.TrafficGuardProperties;
import com.ticketwar.backend.traffic.exception.TrafficErrorCode;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

@ExtendWith(MockitoExtension.class)
class TrafficRateLimitServiceTest {

  private static final Clock FIXED_CLOCK =
      Clock.fixed(Instant.parse("2026-07-01T00:00:00Z"), ZoneOffset.UTC);

  @Mock private StringRedisTemplate redisTemplate;
  @Mock private ValueOperations<String, String> valueOperations;

  private TrafficRateLimitService service;

  @BeforeEach
  void setUp() {
    TrafficGuardProperties properties = new TrafficGuardProperties();
    properties.setRateLimitPerMinuteByIp(3);
    properties.setRateLimitPerMinuteByUser(2);

    Mockito.lenient().when(redisTemplate.opsForValue()).thenReturn(valueOperations);
    service = new TrafficRateLimitService(redisTemplate, properties, FIXED_CLOCK);
  }

  @Test
  void verifyRequest_shouldApplyIpAndUserRateLimit() {
    when(valueOperations.increment(anyString())).thenReturn(1L, 1L);

    service.verifyRequest(10L, "1.2.3.4", ":api:v1:reservations:hold");

    ArgumentCaptor<String> keyCaptor = ArgumentCaptor.forClass(String.class);
    verify(valueOperations, times(2)).increment(keyCaptor.capture());
    verify(redisTemplate, times(2)).expire(anyString(), eq(Duration.ofMinutes(2)));

    List<String> keys = keyCaptor.getAllValues();
    assertEquals(2, keys.size());
    assertEquals(true, keys.stream().anyMatch(key -> key.contains("traffic:rate:ip:")));
    assertEquals(true, keys.stream().anyMatch(key -> key.contains("traffic:rate:user:")));
    assertEquals(true, keys.stream().anyMatch(key -> key.contains("1.2.3.4")));
    assertEquals(true, keys.stream().anyMatch(key -> key.contains(":10:")));
  }

  @Test
  void verifyRequest_shouldUseUnknownIp_whenIpIsBlank() {
    when(valueOperations.increment(anyString())).thenReturn(1L);

    service.verifyRequest(null, "   ", ":api:v1:payments:entry");

    ArgumentCaptor<String> keyCaptor = ArgumentCaptor.forClass(String.class);
    verify(valueOperations).increment(keyCaptor.capture());
    verify(redisTemplate).expire(anyString(), eq(Duration.ofMinutes(2)));
    assertEquals(true, keyCaptor.getValue().contains(":unknown:"));
  }

  @Test
  void verifyRequest_shouldThrowRateLimited_whenRedisReturnsNull() {
    when(valueOperations.increment(anyString())).thenReturn(null);

    BusinessException exception =
        assertThrows(BusinessException.class, () -> service.verifyRequest(1L, "1.1.1.1", ":path"));

    assertEquals(TrafficErrorCode.RATE_LIMITED, exception.getErrorCode());
  }

  @Test
  void verifyRequest_shouldThrowRateLimited_whenCountExceedsLimit() {
    when(valueOperations.increment(anyString())).thenReturn(4L);

    BusinessException exception =
        assertThrows(BusinessException.class, () -> service.verifyRequest(1L, "1.1.1.1", ":path"));

    assertEquals(TrafficErrorCode.RATE_LIMITED, exception.getErrorCode());
  }

  @Test
  void verifyRequest_shouldApplyCustomLimits_whenProvided() {
    when(valueOperations.increment(anyString())).thenReturn(2L);

    BusinessException exception =
        assertThrows(
            BusinessException.class,
            () -> service.verifyRequest(1L, "1.1.1.1", ":custom:path", 1, 1));

    assertEquals(TrafficErrorCode.RATE_LIMITED, exception.getErrorCode());
  }
}

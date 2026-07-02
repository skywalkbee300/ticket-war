package com.ticketwar.backend.traffic.service;

import com.ticketwar.backend.global.exception.BusinessException;
import com.ticketwar.backend.traffic.config.TrafficGuardProperties;
import com.ticketwar.backend.traffic.exception.TrafficErrorCode;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

@Service
public class TrafficRateLimitService {

  private static final String RATE_KEY_IP_PREFIX = "traffic:rate:ip:";
  private static final String RATE_KEY_USER_PREFIX = "traffic:rate:user:";

  private final StringRedisTemplate redisTemplate;
  private final TrafficGuardProperties properties;
  private final Clock clock;

  public TrafficRateLimitService(
      StringRedisTemplate redisTemplate, TrafficGuardProperties properties, Clock clock) {
    this.redisTemplate = redisTemplate;
    this.properties = properties;
    this.clock = clock;
  }

  public void verifyRequest(Long userId, String clientIp, String pathKey) {
    verifyRequest(
        userId,
        clientIp,
        pathKey,
        properties.getRateLimitPerMinuteByIp(),
        properties.getRateLimitPerMinuteByUser());
  }

  public void verifyRequest(
      Long userId, String clientIp, String pathKey, int ipLimitPerMinute, int userLimitPerMinute) {
    if (clientIp == null || clientIp.isBlank()) {
      clientIp = "unknown";
    }

    long minuteBucket = Instant.now(clock).getEpochSecond() / 60;
    verifySingle(
        RATE_KEY_IP_PREFIX + pathKey + ":" + clientIp + ":" + minuteBucket, ipLimitPerMinute);

    if (userId != null) {
      verifySingle(
          RATE_KEY_USER_PREFIX + pathKey + ":" + userId + ":" + minuteBucket, userLimitPerMinute);
    }
  }

  private void verifySingle(String key, int limit) {
    Long count = redisTemplate.opsForValue().increment(key);
    if (count == null) {
      throw new BusinessException(TrafficErrorCode.RATE_LIMITED);
    }
    if (count == 1L) {
      redisTemplate.expire(key, Duration.ofMinutes(2));
    }
    if (count > limit) {
      throw new BusinessException(TrafficErrorCode.RATE_LIMITED);
    }
  }
}

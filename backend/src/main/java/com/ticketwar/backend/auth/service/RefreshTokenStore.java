package com.ticketwar.backend.auth.service;

import java.time.Duration;
import java.util.Set;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

@Component
public class RefreshTokenStore {

  private static final String REFRESH_TOKEN_KEY_PREFIX = "refresh:jti:";
  private static final String REFRESH_TOKEN_USER_INDEX_PREFIX = "refresh:user:";

  private final StringRedisTemplate redisTemplate;

  public RefreshTokenStore(StringRedisTemplate redisTemplate) {
    this.redisTemplate = redisTemplate;
  }

  public void save(String jti, Long userId, Duration ttl) {
    redisTemplate.opsForValue().set(toKey(jti), String.valueOf(userId), ttl);
    String userIndexKey = toUserIndexKey(userId);
    redisTemplate.opsForSet().add(userIndexKey, jti);
    redisTemplate.expire(userIndexKey, ttl);
  }

  public Long findUserIdByJti(String jti) {
    String value = redisTemplate.opsForValue().get(toKey(jti));
    return value != null ? Long.parseLong(value) : null;
  }

  public void delete(String jti) {
    Long userId = findUserIdByJti(jti);
    redisTemplate.delete(toKey(jti));
    if (userId != null) {
      redisTemplate.opsForSet().remove(toUserIndexKey(userId), jti);
    }
  }

  public void deleteAllByUserId(Long userId) {
    String userIndexKey = toUserIndexKey(userId);
    Set<String> jtis = redisTemplate.opsForSet().members(userIndexKey);
    if (jtis != null && !jtis.isEmpty()) {
      redisTemplate.delete(jtis.stream().map(this::toKey).toList());
    }
    redisTemplate.delete(userIndexKey);
  }

  private String toKey(String jti) {
    return REFRESH_TOKEN_KEY_PREFIX + jti;
  }

  private String toUserIndexKey(Long userId) {
    return REFRESH_TOKEN_USER_INDEX_PREFIX + userId + ":jtis";
  }
}

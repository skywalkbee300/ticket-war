package com.ticketwar.backend.account.service;

import java.time.Duration;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

@Component
public class PasswordResetTokenStore {
  private static final String RESET_TOKEN_KEY_PREFIX = "password-reset:token:";

  private final StringRedisTemplate redisTemplate;

  public PasswordResetTokenStore(StringRedisTemplate redisTemplate) {
    this.redisTemplate = redisTemplate;
  }

  public void save(String token, String email, Duration ttl) {
    redisTemplate.opsForValue().set(toKey(token), email, ttl);
  }

  public String consume(String token) {
    return redisTemplate.opsForValue().getAndDelete(toKey(token));
  }

  private static String toKey(String token) {
    return RESET_TOKEN_KEY_PREFIX + token;
  }
}

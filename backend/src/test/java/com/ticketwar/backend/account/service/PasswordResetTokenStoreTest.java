package com.ticketwar.backend.account.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Duration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

@ExtendWith(MockitoExtension.class)
class PasswordResetTokenStoreTest {

  @Mock private StringRedisTemplate redisTemplate;
  @Mock private ValueOperations<String, String> valueOperations;

  private PasswordResetTokenStore passwordResetTokenStore;

  @BeforeEach
  void setUp() {
    when(redisTemplate.opsForValue()).thenReturn(valueOperations);
    passwordResetTokenStore = new PasswordResetTokenStore(redisTemplate);
  }

  @Test
  void save_shouldStoreTokenWithTtl() {
    Duration ttl = Duration.ofMinutes(15);

    passwordResetTokenStore.save("reset-token", "fan@example.com", ttl);

    verify(valueOperations).set("password-reset:token:reset-token", "fan@example.com", ttl);
  }

  @Test
  void consume_shouldAtomicallyGetAndDeleteToken() {
    when(valueOperations.getAndDelete("password-reset:token:reset-token"))
        .thenReturn("fan@example.com");

    String email = passwordResetTokenStore.consume("reset-token");

    assertEquals("fan@example.com", email);
    verify(valueOperations).getAndDelete("password-reset:token:reset-token");
  }
}

package com.ticketwar.backend.payment.service;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ticketwar.backend.payment.config.PaymentWebhookProperties;
import java.time.Duration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

@ExtendWith(MockitoExtension.class)
class PaymentWebhookEventStoreTest {

  @Mock private StringRedisTemplate redisTemplate;
  @Mock private ValueOperations<String, String> valueOperations;

  private PaymentWebhookEventStore eventStore;

  @BeforeEach
  void setUp() {
    PaymentWebhookProperties properties = new PaymentWebhookProperties();
    properties.setDedupeTtlSeconds(30);
    Mockito.lenient().when(redisTemplate.opsForValue()).thenReturn(valueOperations);
    eventStore = new PaymentWebhookEventStore(redisTemplate, properties);
  }

  @Test
  void markProcessingIfAbsent_shouldReturnTrue_whenLockAcquired() {
    when(valueOperations.setIfAbsent(
            eq("payment:webhook:event:evt_1"), eq("PROCESSING"), eq(Duration.ofSeconds(30))))
        .thenReturn(true);

    boolean acquired = eventStore.markProcessingIfAbsent("evt_1");

    assertTrue(acquired);
  }

  @Test
  void markProcessingIfAbsent_shouldReturnFalse_whenAlreadyExists() {
    when(valueOperations.setIfAbsent(
            eq("payment:webhook:event:evt_1"), eq("PROCESSING"), eq(Duration.ofSeconds(30))))
        .thenReturn(false);

    boolean acquired = eventStore.markProcessingIfAbsent("evt_1");

    assertFalse(acquired);
  }

  @Test
  void clearProcessing_shouldDeleteOnlyWhenStateIsProcessing() {
    when(valueOperations.get("payment:webhook:event:evt_1")).thenReturn("PROCESSING");

    eventStore.clearProcessing("evt_1");

    verify(redisTemplate).delete("payment:webhook:event:evt_1");
  }

  @Test
  void clearProcessing_shouldSkipDeleteWhenStateIsDone() {
    when(valueOperations.get("payment:webhook:event:evt_1")).thenReturn("DONE");

    eventStore.clearProcessing("evt_1");

    verify(redisTemplate, never()).delete("payment:webhook:event:evt_1");
  }

  @Test
  void markProcessed_shouldSetDoneState() {
    eventStore.markProcessed("evt_1");

    verify(valueOperations).set("payment:webhook:event:evt_1", "DONE", Duration.ofSeconds(30));
  }
}

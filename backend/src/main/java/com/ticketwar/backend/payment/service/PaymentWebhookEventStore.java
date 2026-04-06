package com.ticketwar.backend.payment.service;

import com.ticketwar.backend.global.exception.BusinessException;
import com.ticketwar.backend.payment.config.PaymentWebhookProperties;
import com.ticketwar.backend.payment.exception.PaymentErrorCode;
import java.time.Duration;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

@Component
public class PaymentWebhookEventStore {

  private static final String EVENT_KEY_PREFIX = "payment:webhook:event:";
  private static final String STATE_PROCESSING = "PROCESSING";
  private static final String STATE_DONE = "DONE";

  private final StringRedisTemplate redisTemplate;
  private final PaymentWebhookProperties properties;

  public PaymentWebhookEventStore(
      StringRedisTemplate redisTemplate, PaymentWebhookProperties properties) {
    this.redisTemplate = redisTemplate;
    this.properties = properties;
  }

  public boolean markProcessingIfAbsent(String eventId) {
    validateEventId(eventId);
    Boolean acquired =
        redisTemplate
            .opsForValue()
            .setIfAbsent(
                toEventKey(eventId),
                STATE_PROCESSING,
                Duration.ofSeconds(properties.getDedupeTtlSeconds()));
    return Boolean.TRUE.equals(acquired);
  }

  public void markProcessed(String eventId) {
    validateEventId(eventId);
    redisTemplate
        .opsForValue()
        .set(toEventKey(eventId), STATE_DONE, Duration.ofSeconds(properties.getDedupeTtlSeconds()));
  }

  public void clearProcessing(String eventId) {
    validateEventId(eventId);
    String key = toEventKey(eventId);
    String state = redisTemplate.opsForValue().get(key);
    if (STATE_PROCESSING.equals(state)) {
      redisTemplate.delete(key);
    }
  }

  private void validateEventId(String eventId) {
    if (eventId == null || eventId.isBlank()) {
      throw new BusinessException(PaymentErrorCode.PAYMENT_WEBHOOK_INVALID_EVENT);
    }
  }

  private String toEventKey(String eventId) {
    return EVENT_KEY_PREFIX + eventId;
  }
}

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

  private final StringRedisTemplate redisTemplate;
  private final PaymentWebhookProperties properties;

  public PaymentWebhookEventStore(
      StringRedisTemplate redisTemplate, PaymentWebhookProperties properties) {
    this.redisTemplate = redisTemplate;
    this.properties = properties;
  }

  public boolean isProcessed(String eventId) {
    validateEventId(eventId);
    return Boolean.TRUE.equals(redisTemplate.hasKey(toEventKey(eventId)));
  }

  public void markProcessed(String eventId) {
    validateEventId(eventId);
    redisTemplate
        .opsForValue()
        .set(toEventKey(eventId), "DONE", Duration.ofSeconds(properties.getDedupeTtlSeconds()));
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

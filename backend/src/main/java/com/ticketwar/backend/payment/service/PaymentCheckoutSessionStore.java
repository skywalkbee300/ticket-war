package com.ticketwar.backend.payment.service;

import com.ticketwar.backend.global.exception.BusinessException;
import com.ticketwar.backend.payment.config.PaymentCheckoutProperties;
import com.ticketwar.backend.payment.exception.PaymentErrorCode;
import java.time.Duration;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

@Component
public class PaymentCheckoutSessionStore {

  private static final String SESSION_KEY_PREFIX = "payment:checkout:session:";

  private final StringRedisTemplate redisTemplate;
  private final PaymentCheckoutProperties properties;

  public PaymentCheckoutSessionStore(
      StringRedisTemplate redisTemplate, PaymentCheckoutProperties properties) {
    this.redisTemplate = redisTemplate;
    this.properties = properties;
  }

  public void registerSession(PaymentCheckoutTokenPayload payload) {
    String sessionKey = toSessionKey(payload.jti());
    String sessionValue = toExpectedValue(payload);
    redisTemplate
        .opsForValue()
        .set(sessionKey, sessionValue, Duration.ofSeconds(properties.getTtlSeconds()));
  }

  public void consumeSession(PaymentCheckoutTokenPayload payload) {
    String sessionKey = toSessionKey(payload.jti());
    String expected = toExpectedValue(payload);
    String actual = redisTemplate.opsForValue().get(sessionKey);

    if (actual == null) {
      throw new BusinessException(PaymentErrorCode.PAYMENT_CHECKOUT_TOKEN_REUSED);
    }
    if (!expected.equals(actual)) {
      throw new BusinessException(PaymentErrorCode.PAYMENT_CHECKOUT_TOKEN_INVALID);
    }

    Boolean deleted = redisTemplate.delete(sessionKey);
    if (!Boolean.TRUE.equals(deleted)) {
      throw new BusinessException(PaymentErrorCode.PAYMENT_CHECKOUT_TOKEN_REUSED);
    }
  }

  private String toSessionKey(String jti) {
    return SESSION_KEY_PREFIX + jti;
  }

  private String toExpectedValue(PaymentCheckoutTokenPayload payload) {
    return payload.userId()
        + ":"
        + payload.gameId()
        + ":"
        + payload.paymentRequestIds().size()
        + ":"
        + payload.provider();
  }
}

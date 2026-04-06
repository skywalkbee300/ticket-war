package com.ticketwar.backend.payment.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ticketwar.backend.global.exception.BusinessException;
import com.ticketwar.backend.payment.config.PaymentCheckoutProperties;
import com.ticketwar.backend.payment.exception.PaymentErrorCode;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

@ExtendWith(MockitoExtension.class)
class PaymentCheckoutSessionStoreTest {

  @Mock private StringRedisTemplate redisTemplate;
  @Mock private ValueOperations<String, String> valueOperations;

  private PaymentCheckoutSessionStore store;

  @BeforeEach
  void setUp() {
    PaymentCheckoutProperties properties = new PaymentCheckoutProperties();
    properties.setTtlSeconds(90);

    Mockito.lenient().when(redisTemplate.opsForValue()).thenReturn(valueOperations);
    store = new PaymentCheckoutSessionStore(redisTemplate, properties);
  }

  @Test
  void registerSession_shouldPersistSessionWithTtl() {
    PaymentCheckoutTokenPayload payload =
        new PaymentCheckoutTokenPayload(
            "jti-1",
            1L,
            10L,
            "TICKET_WAR_SANDBOX",
            List.of("pay_1", "pay_2"),
            Instant.now().plusSeconds(60).getEpochSecond(),
            "v1");

    store.registerSession(payload);

    verify(valueOperations)
        .set(
            eq("payment:checkout:session:jti-1"),
            eq("1:10:2:TICKET_WAR_SANDBOX"),
            eq(Duration.ofSeconds(90)));
  }

  @Test
  void consumeSession_shouldThrowReused_whenSessionMissing() {
    PaymentCheckoutTokenPayload payload =
        new PaymentCheckoutTokenPayload(
            "jti-1",
            1L,
            10L,
            "TICKET_WAR_SANDBOX",
            List.of("pay_1"),
            Instant.now().plusSeconds(60).getEpochSecond(),
            "v1");
    when(valueOperations.get("payment:checkout:session:jti-1")).thenReturn(null);

    BusinessException exception =
        assertThrows(BusinessException.class, () -> store.consumeSession(payload));

    assertEquals(PaymentErrorCode.PAYMENT_CHECKOUT_TOKEN_REUSED, exception.getErrorCode());
  }

  @Test
  void consumeSession_shouldThrowInvalid_whenStoredBindingMismatch() {
    PaymentCheckoutTokenPayload payload =
        new PaymentCheckoutTokenPayload(
            "jti-1",
            1L,
            10L,
            "TICKET_WAR_SANDBOX",
            List.of("pay_1"),
            Instant.now().plusSeconds(60).getEpochSecond(),
            "v1");
    when(valueOperations.get("payment:checkout:session:jti-1"))
        .thenReturn("2:10:1:TICKET_WAR_SANDBOX");

    BusinessException exception =
        assertThrows(BusinessException.class, () -> store.consumeSession(payload));

    assertEquals(PaymentErrorCode.PAYMENT_CHECKOUT_TOKEN_INVALID, exception.getErrorCode());
  }

  @Test
  void consumeSession_shouldThrowReused_whenDeleteFails() {
    PaymentCheckoutTokenPayload payload =
        new PaymentCheckoutTokenPayload(
            "jti-1",
            1L,
            10L,
            "TICKET_WAR_SANDBOX",
            List.of("pay_1"),
            Instant.now().plusSeconds(60).getEpochSecond(),
            "v1");
    when(valueOperations.get("payment:checkout:session:jti-1"))
        .thenReturn("1:10:1:TICKET_WAR_SANDBOX");
    when(redisTemplate.delete("payment:checkout:session:jti-1")).thenReturn(false);

    BusinessException exception =
        assertThrows(BusinessException.class, () -> store.consumeSession(payload));

    assertEquals(PaymentErrorCode.PAYMENT_CHECKOUT_TOKEN_REUSED, exception.getErrorCode());
  }

  @Test
  void consumeSession_shouldDeleteKey_whenValid() {
    PaymentCheckoutTokenPayload payload =
        new PaymentCheckoutTokenPayload(
            "jti-1",
            1L,
            10L,
            "TICKET_WAR_SANDBOX",
            List.of("pay_1"),
            Instant.now().plusSeconds(60).getEpochSecond(),
            "v1");
    when(valueOperations.get("payment:checkout:session:jti-1"))
        .thenReturn("1:10:1:TICKET_WAR_SANDBOX");
    when(redisTemplate.delete("payment:checkout:session:jti-1")).thenReturn(true);

    store.consumeSession(payload);

    verify(redisTemplate).delete("payment:checkout:session:jti-1");
  }
}

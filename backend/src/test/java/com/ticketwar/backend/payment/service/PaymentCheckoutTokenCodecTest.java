package com.ticketwar.backend.payment.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.ticketwar.backend.global.exception.BusinessException;
import com.ticketwar.backend.payment.config.PaymentCheckoutProperties;
import com.ticketwar.backend.payment.exception.PaymentErrorCode;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class PaymentCheckoutTokenCodecTest {

  private PaymentCheckoutTokenCodec codec;

  @BeforeEach
  void setUp() {
    PaymentCheckoutProperties properties = new PaymentCheckoutProperties();
    properties.setTokenSecret("test-payment-checkout-token-secret");
    codec = new PaymentCheckoutTokenCodec(properties);
  }

  @Test
  void encodeAndDecode_shouldRoundTripPayload() {
    PaymentCheckoutTokenPayload payload =
        new PaymentCheckoutTokenPayload(
            "jti-1",
            1L,
            10L,
            List.of("pay_1", "pay_2"),
            Instant.now().plusSeconds(60).getEpochSecond(),
            "v1");

    String token = codec.encode(payload);
    PaymentCheckoutTokenPayload decoded = codec.decodeAndValidate(token);

    assertEquals(payload.jti(), decoded.jti());
    assertEquals(payload.userId(), decoded.userId());
    assertEquals(payload.gameId(), decoded.gameId());
    assertEquals(payload.paymentRequestIds(), decoded.paymentRequestIds());
  }

  @Test
  void decodeAndValidate_shouldThrowWhenSignatureInvalid() {
    PaymentCheckoutTokenPayload payload =
        new PaymentCheckoutTokenPayload(
            "jti-1",
            1L,
            10L,
            List.of("pay_1"),
            Instant.now().plusSeconds(60).getEpochSecond(),
            "v1");

    String token = codec.encode(payload);
    String tamperedToken = token.substring(0, token.length() - 1) + "x";

    BusinessException exception =
        assertThrows(BusinessException.class, () -> codec.decodeAndValidate(tamperedToken));

    assertEquals(PaymentErrorCode.PAYMENT_CHECKOUT_TOKEN_INVALID, exception.getErrorCode());
  }

  @Test
  void decodeAndValidate_shouldThrowWhenExpired() {
    PaymentCheckoutTokenPayload payload =
        new PaymentCheckoutTokenPayload(
            "jti-1",
            1L,
            10L,
            List.of("pay_1"),
            Instant.now().minusSeconds(1).getEpochSecond(),
            "v1");

    String token = codec.encode(payload);

    BusinessException exception =
        assertThrows(BusinessException.class, () -> codec.decodeAndValidate(token));

    assertEquals(PaymentErrorCode.PAYMENT_CHECKOUT_TOKEN_EXPIRED, exception.getErrorCode());
  }
}

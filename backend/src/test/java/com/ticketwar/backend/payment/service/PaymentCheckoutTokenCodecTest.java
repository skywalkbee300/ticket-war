package com.ticketwar.backend.payment.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.ticketwar.backend.global.exception.BusinessException;
import com.ticketwar.backend.payment.config.PaymentCheckoutProperties;
import com.ticketwar.backend.payment.exception.PaymentErrorCode;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Base64;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class PaymentCheckoutTokenCodecTest {

  private static final Clock FIXED_CLOCK =
      Clock.fixed(Instant.parse("2026-07-01T00:00:00Z"), ZoneOffset.UTC);

  private PaymentCheckoutTokenCodec codec;

  @BeforeEach
  void setUp() {
    PaymentCheckoutProperties properties = new PaymentCheckoutProperties();
    properties.setTokenSecret("test-payment-checkout-token-secret");
    codec = new PaymentCheckoutTokenCodec(properties, FIXED_CLOCK);
  }

  @Test
  void encodeAndDecode_shouldRoundTripPayload() {
    PaymentCheckoutTokenPayload payload =
        new PaymentCheckoutTokenPayload(
            "jti-1",
            1L,
            10L,
            "TICKET_WAR_SANDBOX",
            List.of("pay_1", "pay_2"),
            Instant.now(FIXED_CLOCK).plusSeconds(60).getEpochSecond(),
            "v1");

    String token = codec.encode(payload);
    PaymentCheckoutTokenPayload decoded = codec.decodeAndValidate(token);

    assertEquals(payload.jti(), decoded.jti());
    assertEquals(payload.userId(), decoded.userId());
    assertEquals(payload.gameId(), decoded.gameId());
    assertEquals(payload.provider(), decoded.provider());
    assertEquals(payload.paymentRequestIds(), decoded.paymentRequestIds());
  }

  @Test
  void decodeAndValidate_shouldThrowWhenSignatureInvalid() {
    PaymentCheckoutTokenPayload payload =
        new PaymentCheckoutTokenPayload(
            "jti-1",
            1L,
            10L,
            "TICKET_WAR_SANDBOX",
            List.of("pay_1"),
            Instant.now(FIXED_CLOCK).plusSeconds(60).getEpochSecond(),
            "v1");

    String token = codec.encode(payload);
    String[] tokenParts = token.split("\\.");
    byte[] signatureBytes = Base64.getUrlDecoder().decode(tokenParts[1]);
    signatureBytes[0] ^= 0x01;
    String tamperedSignature =
        Base64.getUrlEncoder().withoutPadding().encodeToString(signatureBytes);
    String tamperedToken = tokenParts[0] + "." + tamperedSignature;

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
            "TICKET_WAR_SANDBOX",
            List.of("pay_1"),
            Instant.now(FIXED_CLOCK).minusSeconds(1).getEpochSecond(),
            "v1");

    String token = codec.encode(payload);

    BusinessException exception =
        assertThrows(BusinessException.class, () -> codec.decodeAndValidate(token));

    assertEquals(PaymentErrorCode.PAYMENT_CHECKOUT_TOKEN_EXPIRED, exception.getErrorCode());
  }
}

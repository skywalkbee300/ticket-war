package com.ticketwar.paymentservice.payment.checkout;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ticketwar.paymentservice.payment.config.PaymentCheckoutProperties;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Base64;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

class PaymentCheckoutTokenCodecTest {
  private static final Clock CLOCK =
      Clock.fixed(Instant.parse("2026-07-13T00:00:00Z"), ZoneOffset.UTC);

  @Test
  void decodeAndValidate_shouldRoundTripSignedPayloadAndRejectTampering() {
    PaymentCheckoutProperties properties = new PaymentCheckoutProperties();
    properties.setTokenSecret("test-checkout-secret-at-least-32-bytes");
    PaymentCheckoutTokenCodec codec =
        new PaymentCheckoutTokenCodec(properties, new ObjectMapper(), CLOCK);
    PaymentCheckoutTokenPayload payload =
        new PaymentCheckoutTokenPayload(
            "jti-1",
            10L,
            20L,
            "TICKET_WAR_SANDBOX",
            List.of("pay-1"),
            "CARD",
            "신용카드",
            Instant.now(CLOCK).plusSeconds(300).getEpochSecond(),
            "v1");

    String token = codec.encode(payload);

    assertThat(codec.decodeAndValidate(token)).isEqualTo(payload);
    String[] tokenParts = token.split("\\.");
    byte[] signatureBytes = Base64.getUrlDecoder().decode(tokenParts[1]);
    signatureBytes[0] ^= 0x01;
    String tamperedSignature =
        Base64.getUrlEncoder().withoutPadding().encodeToString(signatureBytes);
    String tampered = tokenParts[0] + "." + tamperedSignature;
    assertThatThrownBy(() -> codec.decodeAndValidate(tampered))
        .isInstanceOf(ResponseStatusException.class);
  }
}

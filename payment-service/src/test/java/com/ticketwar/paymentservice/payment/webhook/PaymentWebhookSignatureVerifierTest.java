package com.ticketwar.paymentservice.payment.webhook;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.ticketwar.paymentservice.payment.config.PaymentWebhookProperties;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

class PaymentWebhookSignatureVerifierTest {

  private static final long TIMESTAMP = 1_783_900_800L;

  private PaymentWebhookProperties properties;
  private PaymentWebhookSignatureVerifier verifier;

  @BeforeEach
  void setUp() {
    properties = new PaymentWebhookProperties();
    properties.setSecret("webhook-secret");
    properties.setTimestampToleranceSeconds(300);
    verifier =
        new PaymentWebhookSignatureVerifier(
            properties, Clock.fixed(Instant.ofEpochSecond(TIMESTAMP), ZoneOffset.UTC));
  }

  @Test
  void verify_shouldAcceptValidHmacSignature() throws Exception {
    String body = "{\"eventId\":\"event-1\"}";

    assertThatCode(
            () -> verifier.verify(body, String.valueOf(TIMESTAMP), sign(TIMESTAMP + "." + body)))
        .doesNotThrowAnyException();
  }

  @Test
  void verify_shouldRejectInvalidSignature() {
    assertThatThrownBy(() -> verifier.verify("{}", String.valueOf(TIMESTAMP), "invalid"))
        .isInstanceOf(ResponseStatusException.class)
        .hasMessageContaining("Invalid payment webhook signature");
  }

  @Test
  void verify_shouldRejectExpiredTimestamp() throws Exception {
    long expiredTimestamp = TIMESTAMP - 301;
    String body = "{}";

    assertThatThrownBy(
            () ->
                verifier.verify(
                    body, String.valueOf(expiredTimestamp), sign(expiredTimestamp + "." + body)))
        .isInstanceOf(ResponseStatusException.class)
        .hasMessageContaining("Invalid payment webhook timestamp");
  }

  private String sign(String payload) throws Exception {
    Mac mac = Mac.getInstance("HmacSHA256");
    mac.init(
        new SecretKeySpec(properties.getSecret().getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
    byte[] digest = mac.doFinal(payload.getBytes(StandardCharsets.UTF_8));
    StringBuilder signature = new StringBuilder(digest.length * 2);
    for (byte value : digest) {
      signature.append(String.format("%02x", value & 0xff));
    }
    return signature.toString();
  }
}

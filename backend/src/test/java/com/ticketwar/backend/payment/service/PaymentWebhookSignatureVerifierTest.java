package com.ticketwar.backend.payment.service;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.ticketwar.backend.global.exception.BusinessException;
import com.ticketwar.backend.payment.config.PaymentWebhookProperties;
import com.ticketwar.backend.payment.exception.PaymentErrorCode;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class PaymentWebhookSignatureVerifierTest {

  private static final String SECRET = "test-payment-webhook-secret-123";

  private PaymentWebhookSignatureVerifier verifier;

  @BeforeEach
  void setUp() {
    PaymentWebhookProperties properties = new PaymentWebhookProperties();
    properties.setSecret(SECRET);
    properties.setTimestampToleranceSeconds(300);
    verifier = new PaymentWebhookSignatureVerifier(properties);
  }

  @Test
  void verify_shouldPass_whenSignatureAndTimestampAreValid() {
    String body =
        "{\"eventId\":\"evt_1\",\"paymentRequestId\":\"pay_1\",\"eventType\":\"PAYMENT_SUCCEEDED\"}";
    long timestamp = Instant.now().getEpochSecond();
    String signature = "sha256=" + signHex(timestamp + "." + body);

    assertDoesNotThrow(() -> verifier.verify(body, String.valueOf(timestamp), signature));
  }

  @Test
  void verify_shouldThrowInvalidSignature_whenSignatureMismatched() {
    String body = "{\"eventId\":\"evt_1\"}";
    long timestamp = Instant.now().getEpochSecond();

    BusinessException exception =
        assertThrows(
            BusinessException.class,
            () -> verifier.verify(body, String.valueOf(timestamp), "sha256=invalid-signature"));

    assertEquals(PaymentErrorCode.PAYMENT_WEBHOOK_INVALID_SIGNATURE, exception.getErrorCode());
  }

  @Test
  void verify_shouldThrowInvalidTimestamp_whenTimestampIsOutOfRange() {
    String body = "{\"eventId\":\"evt_1\"}";
    long oldTimestamp = Instant.now().minusSeconds(1000).getEpochSecond();
    String signature = "sha256=" + signHex(oldTimestamp + "." + body);

    BusinessException exception =
        assertThrows(
            BusinessException.class,
            () -> verifier.verify(body, String.valueOf(oldTimestamp), signature));

    assertEquals(PaymentErrorCode.PAYMENT_WEBHOOK_INVALID_TIMESTAMP, exception.getErrorCode());
  }

  private String signHex(String payload) {
    try {
      Mac mac = Mac.getInstance("HmacSHA256");
      mac.init(new SecretKeySpec(SECRET.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
      byte[] digest = mac.doFinal(payload.getBytes(StandardCharsets.UTF_8));
      StringBuilder builder = new StringBuilder(digest.length * 2);
      for (byte b : digest) {
        builder.append(String.format("%02x", b));
      }
      return builder.toString();
    } catch (Exception exception) {
      throw new IllegalStateException(exception);
    }
  }
}

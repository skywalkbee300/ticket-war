package com.ticketwar.backend.payment.service;

import com.ticketwar.backend.global.exception.BusinessException;
import com.ticketwar.backend.payment.config.PaymentWebhookProperties;
import com.ticketwar.backend.payment.exception.PaymentErrorCode;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Clock;
import java.time.Instant;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.stereotype.Component;

@Component
public class PaymentWebhookSignatureVerifier {

  private final PaymentWebhookProperties properties;
  private final Clock clock;

  public PaymentWebhookSignatureVerifier(PaymentWebhookProperties properties, Clock clock) {
    this.properties = properties;
    this.clock = clock;
  }

  public void verify(String rawBody, String timestampHeader, String signatureHeader) {
    long timestamp = parseAndValidateTimestamp(timestampHeader);
    String expected = signHex(timestamp + "." + rawBody);
    String provided = normalizeSignature(signatureHeader);

    if (!MessageDigest.isEqual(
        expected.getBytes(StandardCharsets.UTF_8), provided.getBytes(StandardCharsets.UTF_8))) {
      throw new BusinessException(PaymentErrorCode.PAYMENT_WEBHOOK_INVALID_SIGNATURE);
    }
  }

  private long parseAndValidateTimestamp(String timestampHeader) {
    if (timestampHeader == null || timestampHeader.isBlank()) {
      throw new BusinessException(PaymentErrorCode.PAYMENT_WEBHOOK_INVALID_TIMESTAMP);
    }

    long timestamp;
    try {
      timestamp = Long.parseLong(timestampHeader.trim());
    } catch (NumberFormatException exception) {
      throw new BusinessException(PaymentErrorCode.PAYMENT_WEBHOOK_INVALID_TIMESTAMP);
    }

    long now = Instant.now(clock).getEpochSecond();
    long tolerance = properties.getTimestampToleranceSeconds();
    if (Math.abs(now - timestamp) > tolerance) {
      throw new BusinessException(PaymentErrorCode.PAYMENT_WEBHOOK_INVALID_TIMESTAMP);
    }
    return timestamp;
  }

  private String normalizeSignature(String signatureHeader) {
    if (signatureHeader == null || signatureHeader.isBlank()) {
      throw new BusinessException(PaymentErrorCode.PAYMENT_WEBHOOK_INVALID_SIGNATURE);
    }
    String normalized = signatureHeader.trim();
    if (normalized.startsWith("sha256=")) {
      normalized = normalized.substring("sha256=".length());
    }
    return normalized.toLowerCase();
  }

  private String signHex(String payload) {
    try {
      Mac mac = Mac.getInstance("HmacSHA256");
      mac.init(
          new SecretKeySpec(properties.getSecret().getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
      byte[] digest = mac.doFinal(payload.getBytes(StandardCharsets.UTF_8));
      StringBuilder builder = new StringBuilder(digest.length * 2);
      for (byte b : digest) {
        builder.append(String.format("%02x", b));
      }
      return builder.toString();
    } catch (Exception exception) {
      throw new IllegalStateException("Failed to verify payment webhook signature", exception);
    }
  }
}

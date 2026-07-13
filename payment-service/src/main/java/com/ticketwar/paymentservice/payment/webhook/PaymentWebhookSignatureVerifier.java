package com.ticketwar.paymentservice.payment.webhook;

import com.ticketwar.paymentservice.payment.config.PaymentWebhookProperties;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Clock;
import java.time.Instant;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

@Component
public class PaymentWebhookSignatureVerifier {

  private final PaymentWebhookProperties properties;
  private final Clock clock;

  public PaymentWebhookSignatureVerifier(PaymentWebhookProperties properties, Clock clock) {
    this.properties = properties;
    this.clock = clock;
  }

  public void verify(String rawBody, String timestampHeader, String signatureHeader) {
    long timestamp = parseTimestamp(timestampHeader);
    String expected = signHex(timestamp + "." + rawBody);
    String provided = normalizeSignature(signatureHeader);
    if (!MessageDigest.isEqual(
        expected.getBytes(StandardCharsets.UTF_8), provided.getBytes(StandardCharsets.UTF_8))) {
      throw invalidSignature();
    }
  }

  private long parseTimestamp(String header) {
    if (header == null || header.isBlank()) {
      throw invalidTimestamp();
    }
    try {
      long timestamp = Long.parseLong(header.trim());
      if (Math.abs(Instant.now(clock).getEpochSecond() - timestamp)
          > properties.getTimestampToleranceSeconds()) {
        throw invalidTimestamp();
      }
      return timestamp;
    } catch (NumberFormatException exception) {
      throw invalidTimestamp();
    }
  }

  private String normalizeSignature(String header) {
    if (header == null || header.isBlank()) {
      throw invalidSignature();
    }
    String normalized = header.trim();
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
      for (byte value : digest) {
        builder.append(String.format("%02x", value & 0xff));
      }
      return builder.toString();
    } catch (Exception exception) {
      throw new IllegalStateException("Failed to verify payment webhook signature.", exception);
    }
  }

  private ResponseStatusException invalidSignature() {
    return new ResponseStatusException(
        HttpStatus.UNAUTHORIZED, "Invalid payment webhook signature.");
  }

  private ResponseStatusException invalidTimestamp() {
    return new ResponseStatusException(
        HttpStatus.BAD_REQUEST, "Invalid payment webhook timestamp.");
  }
}

package com.ticketwar.backend.payment.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ticketwar.backend.global.exception.BusinessException;
import com.ticketwar.backend.payment.config.PaymentCheckoutProperties;
import com.ticketwar.backend.payment.exception.PaymentErrorCode;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.util.Base64;
import java.util.Map;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.stereotype.Component;

@Component
public class PaymentCheckoutTokenCodec {

  private static final TypeReference<Map<String, Object>> MAP_TYPE = new TypeReference<>() {};

  private final PaymentCheckoutProperties properties;
  private final Clock clock;
  private final ObjectMapper objectMapper = new ObjectMapper();

  public PaymentCheckoutTokenCodec(PaymentCheckoutProperties properties, Clock clock) {
    this.properties = properties;
    this.clock = clock;
  }

  public String encode(PaymentCheckoutTokenPayload payload) {
    try {
      byte[] payloadBytes = objectMapper.writeValueAsBytes(payload.toMap());
      String payloadBase64 = Base64.getUrlEncoder().withoutPadding().encodeToString(payloadBytes);
      String signatureBase64 =
          Base64.getUrlEncoder()
              .withoutPadding()
              .encodeToString(sign(payloadBase64.getBytes(StandardCharsets.UTF_8)));
      return payloadBase64 + "." + signatureBase64;
    } catch (Exception exception) {
      throw new IllegalStateException("Failed to encode payment checkout token", exception);
    }
  }

  public PaymentCheckoutTokenPayload decodeAndValidate(String token) {
    if (token == null || token.isBlank()) {
      throw new BusinessException(PaymentErrorCode.PAYMENT_CHECKOUT_TOKEN_INVALID);
    }

    String[] parts = token.split("\\.");
    if (parts.length != 2) {
      throw new BusinessException(PaymentErrorCode.PAYMENT_CHECKOUT_TOKEN_INVALID);
    }

    String payloadBase64 = parts[0];
    String signatureBase64 = parts[1];

    byte[] expectedSignature = sign(payloadBase64.getBytes(StandardCharsets.UTF_8));
    byte[] providedSignature;
    try {
      providedSignature = Base64.getUrlDecoder().decode(signatureBase64);
    } catch (IllegalArgumentException exception) {
      throw new BusinessException(PaymentErrorCode.PAYMENT_CHECKOUT_TOKEN_INVALID);
    }

    if (!java.security.MessageDigest.isEqual(expectedSignature, providedSignature)) {
      throw new BusinessException(PaymentErrorCode.PAYMENT_CHECKOUT_TOKEN_INVALID);
    }

    try {
      byte[] payloadBytes = Base64.getUrlDecoder().decode(payloadBase64);
      Map<String, Object> payloadMap = objectMapper.readValue(payloadBytes, MAP_TYPE);
      PaymentCheckoutTokenPayload payload = PaymentCheckoutTokenPayload.from(payloadMap);
      if (payload.expiresAtEpochSeconds() <= Instant.now(clock).getEpochSecond()) {
        throw new BusinessException(PaymentErrorCode.PAYMENT_CHECKOUT_TOKEN_EXPIRED);
      }
      return payload;
    } catch (BusinessException exception) {
      throw exception;
    } catch (Exception exception) {
      throw new BusinessException(PaymentErrorCode.PAYMENT_CHECKOUT_TOKEN_INVALID);
    }
  }

  private byte[] sign(byte[] message) {
    try {
      Mac mac = Mac.getInstance("HmacSHA256");
      mac.init(
          new SecretKeySpec(
              properties.getTokenSecret().getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
      return mac.doFinal(message);
    } catch (Exception exception) {
      throw new IllegalStateException("Failed to sign payment checkout token", exception);
    }
  }
}

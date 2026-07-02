package com.ticketwar.backend.traffic.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ticketwar.backend.global.exception.BusinessException;
import com.ticketwar.backend.traffic.config.TrafficGuardProperties;
import com.ticketwar.backend.traffic.exception.TrafficErrorCode;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Base64;
import java.util.HashMap;
import java.util.Map;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class QueueTokenCodecTest {

  private static final String SECRET = "queue-secret-for-test-123456";
  private static final Clock FIXED_CLOCK =
      Clock.fixed(Instant.parse("2026-07-01T00:00:00Z"), ZoneOffset.UTC);

  private QueueTokenCodec codec;

  @BeforeEach
  void setUp() {
    TrafficGuardProperties properties = new TrafficGuardProperties();
    properties.setQueueTokenSecret(SECRET);
    codec = new QueueTokenCodec(properties, FIXED_CLOCK);
  }

  @Test
  void encodeDecode_shouldRoundTrip_whenTokenIsValid() {
    QueueTokenPayload payload =
        new QueueTokenPayload(
            "jti-1", 10L, 20L, Instant.now(FIXED_CLOCK).plusSeconds(60).getEpochSecond(), "v1");

    String token = codec.encode(payload);
    QueueTokenPayload decoded = codec.decodeAndValidate(token);

    assertEquals(payload.jti(), decoded.jti());
    assertEquals(payload.userId(), decoded.userId());
    assertEquals(payload.gameId(), decoded.gameId());
    assertEquals(payload.tokenVersion(), decoded.tokenVersion());
    assertTrue(decoded.expiresAtEpochSeconds() >= payload.expiresAtEpochSeconds());
  }

  @Test
  void decode_shouldThrowQueueRequired_whenTokenBlank() {
    BusinessException exception =
        assertThrows(BusinessException.class, () -> codec.decodeAndValidate("   "));

    assertEquals(TrafficErrorCode.QUEUE_REQUIRED, exception.getErrorCode());
  }

  @Test
  void decode_shouldThrowInvalid_whenFormatIsWrong() {
    BusinessException exception =
        assertThrows(BusinessException.class, () -> codec.decodeAndValidate("invalid-token"));

    assertEquals(TrafficErrorCode.QUEUE_TOKEN_INVALID, exception.getErrorCode());
  }

  @Test
  void decode_shouldThrowInvalid_whenSignatureIsTampered() {
    QueueTokenPayload payload =
        new QueueTokenPayload(
            "jti-2", 1L, 2L, Instant.now(FIXED_CLOCK).plusSeconds(60).getEpochSecond(), "v1");
    String token = codec.encode(payload);
    String[] parts = token.split("\\.");
    String signature = parts[1];
    int mutateIndex = Math.max(0, signature.length() / 2);
    String tamperedSignature =
        signature.substring(0, mutateIndex)
            + (signature.charAt(mutateIndex) == 'A' ? 'B' : 'A')
            + signature.substring(mutateIndex + 1);
    String tampered = parts[0] + "." + tamperedSignature;

    BusinessException exception =
        assertThrows(BusinessException.class, () -> codec.decodeAndValidate(tampered));

    assertEquals(TrafficErrorCode.QUEUE_TOKEN_INVALID, exception.getErrorCode());
  }

  @Test
  void decode_shouldThrowExpired_whenTokenExpirationIsPast() {
    QueueTokenPayload payload =
        new QueueTokenPayload(
            "jti-3", 1L, 2L, Instant.now(FIXED_CLOCK).minusSeconds(1).getEpochSecond(), "v1");
    String token = codec.encode(payload);

    BusinessException exception =
        assertThrows(BusinessException.class, () -> codec.decodeAndValidate(token));

    assertEquals(TrafficErrorCode.QUEUE_TOKEN_EXPIRED, exception.getErrorCode());
  }

  @Test
  void decode_shouldThrowInvalid_whenPayloadHasWrongType() throws Exception {
    Map<String, Object> payloadMap = new HashMap<>();
    payloadMap.put("jti", "jti-4");
    payloadMap.put("uid", "not-number");
    payloadMap.put("gid", 2L);
    payloadMap.put("exp", Instant.now(FIXED_CLOCK).plusSeconds(60).getEpochSecond());
    payloadMap.put("ver", "v1");

    String token = signToken(payloadMap);

    BusinessException exception =
        assertThrows(BusinessException.class, () -> codec.decodeAndValidate(token));

    assertEquals(TrafficErrorCode.QUEUE_TOKEN_INVALID, exception.getErrorCode());
  }

  private String signToken(Map<String, Object> payloadMap) throws Exception {
    byte[] payloadBytes = new ObjectMapper().writeValueAsBytes(payloadMap);
    String payloadBase64 = Base64.getUrlEncoder().withoutPadding().encodeToString(payloadBytes);

    Mac mac = Mac.getInstance("HmacSHA256");
    mac.init(new SecretKeySpec(SECRET.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
    String signatureBase64 =
        Base64.getUrlEncoder()
            .withoutPadding()
            .encodeToString(mac.doFinal(payloadBase64.getBytes(StandardCharsets.UTF_8)));

    return payloadBase64 + "." + signatureBase64;
  }
}

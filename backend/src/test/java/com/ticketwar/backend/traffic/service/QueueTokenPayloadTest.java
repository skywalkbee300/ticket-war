package com.ticketwar.backend.traffic.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.ticketwar.backend.global.exception.BusinessException;
import com.ticketwar.backend.traffic.exception.TrafficErrorCode;
import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;

class QueueTokenPayloadTest {

  @Test
  void toMap_shouldContainExpectedFields() {
    QueueTokenPayload payload = new QueueTokenPayload("jti-1", 10L, 20L, 1700000000L, "v1");

    Map<String, Object> map = payload.toMap();

    assertEquals("jti-1", map.get("jti"));
    assertEquals(10L, map.get("uid"));
    assertEquals(20L, map.get("gid"));
    assertEquals(1700000000L, map.get("exp"));
    assertEquals("v1", map.get("ver"));
  }

  @Test
  void from_shouldCreatePayload_whenInputIsValid() {
    Map<String, Object> map = new HashMap<>();
    map.put("jti", "abc");
    map.put("uid", 11);
    map.put("gid", 22L);
    map.put("exp", 1700000010L);
    map.put("ver", "v1");

    QueueTokenPayload payload = QueueTokenPayload.from(map);

    assertEquals("abc", payload.jti());
    assertEquals(11L, payload.userId());
    assertEquals(22L, payload.gameId());
    assertEquals(1700000010L, payload.expiresAtEpochSeconds());
    assertEquals("v1", payload.tokenVersion());
  }

  @Test
  void from_shouldThrowInvalid_whenRequiredFieldMissing() {
    Map<String, Object> map = new HashMap<>();
    map.put("jti", "abc");
    map.put("uid", 11L);
    map.put("gid", 22L);
    map.put("exp", 1700000010L);

    BusinessException exception =
        assertThrows(BusinessException.class, () -> QueueTokenPayload.from(map));

    assertEquals(TrafficErrorCode.QUEUE_TOKEN_INVALID, exception.getErrorCode());
  }

  @Test
  void from_shouldThrowInvalid_whenNumberTypeIsWrong() {
    Map<String, Object> map = new HashMap<>();
    map.put("jti", "abc");
    map.put("uid", "not-number");
    map.put("gid", 22L);
    map.put("exp", 1700000010L);
    map.put("ver", "v1");

    BusinessException exception =
        assertThrows(BusinessException.class, () -> QueueTokenPayload.from(map));

    assertEquals(TrafficErrorCode.QUEUE_TOKEN_INVALID, exception.getErrorCode());
  }
}

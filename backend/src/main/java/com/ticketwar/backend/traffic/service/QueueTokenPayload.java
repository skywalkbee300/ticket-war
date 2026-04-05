package com.ticketwar.backend.traffic.service;

import com.ticketwar.backend.global.exception.BusinessException;
import com.ticketwar.backend.traffic.exception.TrafficErrorCode;
import java.util.LinkedHashMap;
import java.util.Map;

public record QueueTokenPayload(
    String jti, Long userId, Long gameId, long expiresAtEpochSeconds, String tokenVersion) {

  public Map<String, Object> toMap() {
    Map<String, Object> map = new LinkedHashMap<>();
    map.put("jti", jti);
    map.put("uid", userId);
    map.put("gid", gameId);
    map.put("exp", expiresAtEpochSeconds);
    map.put("ver", tokenVersion);
    return map;
  }

  public static QueueTokenPayload from(Map<String, Object> payloadMap) {
    Object jti = payloadMap.get("jti");
    Object uid = payloadMap.get("uid");
    Object gid = payloadMap.get("gid");
    Object exp = payloadMap.get("exp");
    Object ver = payloadMap.get("ver");

    if (!(jti instanceof String jtiValue)
        || uid == null
        || gid == null
        || exp == null
        || !(ver instanceof String versionValue)) {
      throw new BusinessException(TrafficErrorCode.QUEUE_TOKEN_INVALID);
    }

    try {
      long userId = ((Number) uid).longValue();
      long gameId = ((Number) gid).longValue();
      long expiresAt = ((Number) exp).longValue();
      return new QueueTokenPayload(jtiValue, userId, gameId, expiresAt, versionValue);
    } catch (ClassCastException exception) {
      throw new BusinessException(TrafficErrorCode.QUEUE_TOKEN_INVALID);
    }
  }
}

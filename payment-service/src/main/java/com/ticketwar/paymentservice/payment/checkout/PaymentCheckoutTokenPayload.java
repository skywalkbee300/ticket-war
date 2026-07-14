package com.ticketwar.paymentservice.payment.checkout;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public record PaymentCheckoutTokenPayload(
    String jti,
    Long userId,
    Long gameId,
    String provider,
    List<String> paymentRequestIds,
    String paymentMethodType,
    String paymentMethodLabel,
    long expiresAtEpochSeconds,
    String tokenVersion) {

  public PaymentCheckoutTokenPayload {
    paymentRequestIds = paymentRequestIds == null ? List.of() : List.copyOf(paymentRequestIds);
  }

  static PaymentCheckoutTokenPayload from(Map<String, Object> map) {
    try {
      @SuppressWarnings("unchecked")
      List<String> ids = (List<String>) map.get("pids");
      PaymentCheckoutTokenPayload payload =
          new PaymentCheckoutTokenPayload(
              String.valueOf(map.get("jti")),
              Long.valueOf(String.valueOf(map.get("uid"))),
              Long.valueOf(String.valueOf(map.get("gid"))),
              String.valueOf(map.get("prv")),
              ids,
              optional(map.get("pmt")),
              optional(map.get("pml")),
              Long.parseLong(String.valueOf(map.get("exp"))),
              String.valueOf(map.get("ver")));
      if (payload.jti().isBlank()
          || payload.userId() <= 0
          || payload.gameId() <= 0
          || payload.provider().isBlank()
          || payload.paymentRequestIds().isEmpty()
          || payload.paymentRequestIds().stream().anyMatch(id -> id == null || id.isBlank())) {
        throw new IllegalArgumentException("Invalid checkout payload.");
      }
      return payload;
    } catch (RuntimeException exception) {
      throw new IllegalArgumentException("Invalid checkout payload.", exception);
    }
  }

  Map<String, Object> toMap() {
    Map<String, Object> map = new LinkedHashMap<>();
    map.put("jti", jti);
    map.put("uid", userId);
    map.put("gid", gameId);
    map.put("prv", provider);
    map.put("pids", paymentRequestIds);
    if (paymentMethodType != null) map.put("pmt", paymentMethodType);
    if (paymentMethodLabel != null) map.put("pml", paymentMethodLabel);
    map.put("exp", expiresAtEpochSeconds);
    map.put("ver", tokenVersion);
    return map;
  }

  private static String optional(Object value) {
    return value == null || String.valueOf(value).isBlank() ? null : String.valueOf(value).trim();
  }
}

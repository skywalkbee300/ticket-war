package com.ticketwar.backend.payment.service;

import com.ticketwar.backend.global.exception.BusinessException;
import com.ticketwar.backend.payment.exception.PaymentErrorCode;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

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

  public PaymentCheckoutTokenPayload(
      String jti,
      Long userId,
      Long gameId,
      String provider,
      List<String> paymentRequestIds,
      long expiresAtEpochSeconds,
      String tokenVersion) {
    this(
        jti,
        userId,
        gameId,
        provider,
        paymentRequestIds,
        null,
        null,
        expiresAtEpochSeconds,
        tokenVersion);
  }

  public static PaymentCheckoutTokenPayload from(Map<String, Object> payloadMap) {
    try {
      String jti = (String) payloadMap.get("jti");
      Long userId = Long.valueOf(String.valueOf(payloadMap.get("uid")));
      Long gameId = Long.valueOf(String.valueOf(payloadMap.get("gid")));
      String provider = (String) payloadMap.get("prv");
      String paymentMethodType = optionalString(payloadMap.get("pmt"));
      String paymentMethodLabel = optionalString(payloadMap.get("pml"));
      long exp = Long.parseLong(String.valueOf(payloadMap.get("exp")));
      String version = String.valueOf(payloadMap.get("ver"));
      @SuppressWarnings("unchecked")
      List<String> paymentRequestIds = (List<String>) payloadMap.get("pids");

      if (jti == null
          || jti.isBlank()
          || userId <= 0
          || gameId <= 0
          || provider == null
          || provider.isBlank()
          || version == null
          || version.isBlank()
          || paymentRequestIds == null
          || paymentRequestIds.isEmpty()) {
        throw new BusinessException(PaymentErrorCode.PAYMENT_CHECKOUT_TOKEN_INVALID);
      }

      boolean hasInvalidPaymentId =
          paymentRequestIds.stream().anyMatch(id -> id == null || id.isBlank());
      if (hasInvalidPaymentId) {
        throw new BusinessException(PaymentErrorCode.PAYMENT_CHECKOUT_TOKEN_INVALID);
      }

      return new PaymentCheckoutTokenPayload(
          jti,
          userId,
          gameId,
          provider,
          paymentRequestIds,
          paymentMethodType,
          paymentMethodLabel,
          exp,
          version);
    } catch (BusinessException exception) {
      throw exception;
    } catch (Exception exception) {
      throw new BusinessException(PaymentErrorCode.PAYMENT_CHECKOUT_TOKEN_INVALID);
    }
  }

  public Map<String, Object> toMap() {
    Map<String, Object> map = new LinkedHashMap<>();
    map.put("jti", jti);
    map.put("uid", userId);
    map.put("gid", gameId);
    map.put("prv", provider);
    map.put("pids", paymentRequestIds);
    if (hasText(paymentMethodType)) {
      map.put("pmt", paymentMethodType.trim());
    }
    if (hasText(paymentMethodLabel)) {
      map.put("pml", paymentMethodLabel.trim());
    }
    map.put("exp", expiresAtEpochSeconds);
    map.put("ver", tokenVersion);
    return map;
  }

  @Override
  public List<String> paymentRequestIds() {
    return List.copyOf(Objects.requireNonNull(paymentRequestIds));
  }

  private static String optionalString(Object value) {
    if (value == null) {
      return null;
    }
    String text = String.valueOf(value).trim();
    return text.isBlank() ? null : text;
  }

  private static boolean hasText(String value) {
    return value != null && !value.isBlank();
  }
}

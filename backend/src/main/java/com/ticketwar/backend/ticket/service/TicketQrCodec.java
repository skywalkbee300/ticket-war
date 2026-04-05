package com.ticketwar.backend.ticket.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ticketwar.backend.global.exception.BusinessException;
import com.ticketwar.backend.ticket.config.TicketQrProperties;
import com.ticketwar.backend.ticket.exception.TicketErrorCode;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Base64;
import java.util.Map;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.stereotype.Component;

@Component
public class TicketQrCodec {

  private static final TypeReference<Map<String, Object>> MAP_TYPE = new TypeReference<>() {};

  private final TicketQrProperties properties;
  private final ObjectMapper objectMapper = new ObjectMapper();

  public TicketQrCodec(TicketQrProperties properties) {
    this.properties = properties;
  }

  public String encode(TicketQrPayload payload) {
    try {
      byte[] payloadBytes = objectMapper.writeValueAsBytes(payload.toMap());
      String payloadBase64 = Base64.getUrlEncoder().withoutPadding().encodeToString(payloadBytes);
      byte[] signature = sign(payloadBase64.getBytes(StandardCharsets.UTF_8));
      String signatureBase64 = Base64.getUrlEncoder().withoutPadding().encodeToString(signature);
      return payloadBase64 + "." + signatureBase64;
    } catch (Exception exception) {
      throw new IllegalStateException("Failed to encode ticket qr token", exception);
    }
  }

  public TicketQrPayload decodeAndValidate(String token) {
    if (token == null || token.isBlank()) {
      throw new BusinessException(TicketErrorCode.TICKET_QR_INVALID);
    }

    String[] parts = token.split("\\.");
    if (parts.length != 2) {
      throw new BusinessException(TicketErrorCode.TICKET_QR_INVALID);
    }

    String payloadBase64 = parts[0];
    String signatureBase64 = parts[1];

    byte[] expectedSignature = sign(payloadBase64.getBytes(StandardCharsets.UTF_8));
    byte[] providedSignature;
    try {
      providedSignature = Base64.getUrlDecoder().decode(signatureBase64);
    } catch (IllegalArgumentException exception) {
      throw new BusinessException(TicketErrorCode.TICKET_QR_INVALID);
    }

    if (!MessageDigest.isEqual(expectedSignature, providedSignature)) {
      throw new BusinessException(TicketErrorCode.TICKET_QR_INVALID);
    }

    try {
      byte[] payloadBytes = Base64.getUrlDecoder().decode(payloadBase64);
      Map<String, Object> payloadMap = objectMapper.readValue(payloadBytes, MAP_TYPE);
      return TicketQrPayload.from(payloadMap);
    } catch (BusinessException exception) {
      throw exception;
    } catch (Exception exception) {
      throw new BusinessException(TicketErrorCode.TICKET_QR_INVALID);
    }
  }

  private byte[] sign(byte[] message) {
    try {
      Mac mac = Mac.getInstance("HmacSHA256");
      mac.init(
          new SecretKeySpec(properties.getSecret().getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
      return mac.doFinal(message);
    } catch (Exception exception) {
      throw new IllegalStateException("Failed to sign ticket qr token", exception);
    }
  }

  public record TicketQrPayload(int version, String ticketNumber, String qrNonce) {
    private static final String VERSION_KEY = "v";
    private static final String TICKET_NUMBER_KEY = "tn";
    private static final String QR_NONCE_KEY = "n";

    public Map<String, Object> toMap() {
      return Map.of(VERSION_KEY, version, TICKET_NUMBER_KEY, ticketNumber, QR_NONCE_KEY, qrNonce);
    }

    public static TicketQrPayload from(Map<String, Object> map) {
      try {
        int version = ((Number) map.get(VERSION_KEY)).intValue();
        String ticketNumber = String.valueOf(map.get(TICKET_NUMBER_KEY));
        String qrNonce = String.valueOf(map.get(QR_NONCE_KEY));
        if (ticketNumber.isBlank() || qrNonce.isBlank()) {
          throw new BusinessException(TicketErrorCode.TICKET_QR_INVALID);
        }
        return new TicketQrPayload(version, ticketNumber, qrNonce);
      } catch (BusinessException exception) {
        throw exception;
      } catch (Exception exception) {
        throw new BusinessException(TicketErrorCode.TICKET_QR_INVALID);
      }
    }
  }
}

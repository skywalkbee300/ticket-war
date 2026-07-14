package com.ticketwar.ticketservice.ticket.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ticketwar.ticketservice.ticket.config.TicketQrProperties;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Base64;
import java.util.Map;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

@Component
public class TicketQrEncoder {

  private final TicketQrProperties properties;
  private final ObjectMapper objectMapper;

  public TicketQrEncoder(TicketQrProperties properties, ObjectMapper objectMapper) {
    this.properties = properties;
    this.objectMapper = objectMapper;
  }

  public String encode(String ticketNumber, String qrNonce) {
    try {
      byte[] payloadBytes =
          objectMapper.writeValueAsBytes(Map.of("v", 1, "tn", ticketNumber, "n", qrNonce));
      String payload = Base64.getUrlEncoder().withoutPadding().encodeToString(payloadBytes);
      String signature =
          Base64.getUrlEncoder()
              .withoutPadding()
              .encodeToString(sign(payload.getBytes(StandardCharsets.UTF_8)));
      return payload + "." + signature;
    } catch (Exception exception) {
      throw new IllegalStateException("Failed to encode ticket qr token", exception);
    }
  }

  public TicketQrPayload decodeAndValidate(String token) {
    if (token == null || token.isBlank()) {
      throw invalidQr();
    }
    String[] parts = token.trim().split("\\.", -1);
    if (parts.length != 2 || parts[0].isBlank() || parts[1].isBlank()) {
      throw invalidQr();
    }

    try {
      byte[] providedSignature = Base64.getUrlDecoder().decode(parts[1]);
      byte[] expectedSignature = sign(parts[0].getBytes(StandardCharsets.UTF_8));
      if (!MessageDigest.isEqual(expectedSignature, providedSignature)) {
        throw invalidQr();
      }
      JsonNode payload = objectMapper.readTree(Base64.getUrlDecoder().decode(parts[0]));
      int version = payload.path("v").asInt(-1);
      String ticketNumber = payload.path("tn").asText("").trim();
      String qrNonce = payload.path("n").asText("").trim();
      if (version < 1 || ticketNumber.isBlank() || qrNonce.isBlank()) {
        throw invalidQr();
      }
      return new TicketQrPayload(version, ticketNumber, qrNonce);
    } catch (ResponseStatusException exception) {
      throw exception;
    } catch (Exception exception) {
      throw invalidQr();
    }
  }

  private byte[] sign(byte[] message) throws Exception {
    Mac mac = Mac.getInstance("HmacSHA256");
    mac.init(
        new SecretKeySpec(properties.getSecret().getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
    return mac.doFinal(message);
  }

  private ResponseStatusException invalidQr() {
    return new ResponseStatusException(HttpStatus.BAD_REQUEST, "Ticket QR token is invalid.");
  }

  public record TicketQrPayload(int version, String ticketNumber, String qrNonce) {}
}

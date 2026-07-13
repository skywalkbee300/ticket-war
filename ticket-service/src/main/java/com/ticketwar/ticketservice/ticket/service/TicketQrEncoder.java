package com.ticketwar.ticketservice.ticket.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ticketwar.ticketservice.ticket.config.TicketQrProperties;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Map;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.stereotype.Component;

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
      Mac mac = Mac.getInstance("HmacSHA256");
      mac.init(
          new SecretKeySpec(properties.getSecret().getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
      String signature =
          Base64.getUrlEncoder()
              .withoutPadding()
              .encodeToString(mac.doFinal(payload.getBytes(StandardCharsets.UTF_8)));
      return payload + "." + signature;
    } catch (Exception exception) {
      throw new IllegalStateException("Failed to encode ticket qr token", exception);
    }
  }
}

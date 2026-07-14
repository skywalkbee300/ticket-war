package com.ticketwar.paymentservice.payment.checkout;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ticketwar.paymentservice.payment.config.PaymentCheckoutProperties;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Clock;
import java.time.Instant;
import java.util.Base64;
import java.util.Map;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

@Component
public class PaymentCheckoutTokenCodec {
  private static final TypeReference<Map<String, Object>> MAP_TYPE = new TypeReference<>() {};
  private final PaymentCheckoutProperties properties;
  private final ObjectMapper objectMapper;
  private final Clock clock;

  public PaymentCheckoutTokenCodec(
      PaymentCheckoutProperties properties, ObjectMapper objectMapper, Clock clock) {
    this.properties = properties;
    this.objectMapper = objectMapper;
    this.clock = clock;
  }

  public String encode(PaymentCheckoutTokenPayload payload) {
    try {
      String body =
          Base64.getUrlEncoder()
              .withoutPadding()
              .encodeToString(objectMapper.writeValueAsBytes(payload.toMap()));
      String signature =
          Base64.getUrlEncoder()
              .withoutPadding()
              .encodeToString(sign(body.getBytes(StandardCharsets.UTF_8)));
      return body + "." + signature;
    } catch (Exception exception) {
      throw new IllegalStateException("Checkout token encoding failed.", exception);
    }
  }

  public PaymentCheckoutTokenPayload decodeAndValidate(String token) {
    try {
      String[] parts = token == null ? new String[0] : token.split("\\.");
      if (parts.length != 2) throw invalidToken();
      byte[] expected = sign(parts[0].getBytes(StandardCharsets.UTF_8));
      byte[] actual = Base64.getUrlDecoder().decode(parts[1]);
      if (!MessageDigest.isEqual(expected, actual)) throw invalidToken();
      Map<String, Object> map =
          objectMapper.readValue(Base64.getUrlDecoder().decode(parts[0]), MAP_TYPE);
      PaymentCheckoutTokenPayload payload = PaymentCheckoutTokenPayload.from(map);
      if (payload.expiresAtEpochSeconds() <= Instant.now(clock).getEpochSecond()) {
        throw new ResponseStatusException(HttpStatus.GONE, "Checkout token expired.");
      }
      return payload;
    } catch (ResponseStatusException exception) {
      throw exception;
    } catch (Exception exception) {
      throw invalidToken();
    }
  }

  private byte[] sign(byte[] value) throws Exception {
    Mac mac = Mac.getInstance("HmacSHA256");
    mac.init(
        new SecretKeySpec(
            properties.getTokenSecret().getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
    return mac.doFinal(value);
  }

  private ResponseStatusException invalidToken() {
    return new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid checkout token.");
  }
}

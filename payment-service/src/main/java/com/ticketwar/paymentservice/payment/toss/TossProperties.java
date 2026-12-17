package com.ticketwar.paymentservice.payment.toss;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

@Component
@ConfigurationProperties(prefix = "app.payment.toss")
public class TossProperties {
  private String clientKey = "";
  private String secretKey = "";

  public String getClientKey() {
    return clientKey;
  }

  public void setClientKey(String value) {
    clientKey = value;
  }

  public String getSecretKey() {
    return secretKey;
  }

  public void setSecretKey(String value) {
    secretKey = value;
  }

  public void requireTestKeys() {
    if (!clientKey.startsWith("test_gck_") || !secretKey.startsWith("test_gsk_")) {
      throw new ResponseStatusException(
          HttpStatus.SERVICE_UNAVAILABLE, "Matching Toss test widget keys must be configured.");
    }
  }
}

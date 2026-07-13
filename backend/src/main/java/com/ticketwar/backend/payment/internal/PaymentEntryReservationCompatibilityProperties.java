package com.ticketwar.backend.payment.internal;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Component
@ConfigurationProperties(prefix = "app.msa.payment-entry-compatibility.internal-api")
public class PaymentEntryReservationCompatibilityProperties {

  private String token = "";
  private String previousToken = "";
  private String tokenHeader = "X-Internal-Service-Token";

  public String getToken() {
    return token;
  }

  public void setToken(String token) {
    this.token = normalize(token);
  }

  public String getPreviousToken() {
    return previousToken;
  }

  public void setPreviousToken(String previousToken) {
    this.previousToken = normalize(previousToken);
  }

  public String getTokenHeader() {
    return tokenHeader;
  }

  public void setTokenHeader(String tokenHeader) {
    if (tokenHeader != null && !tokenHeader.isBlank()) {
      this.tokenHeader = tokenHeader.trim();
    }
  }

  public boolean isConfigured() {
    return !token.isBlank();
  }

  public boolean matches(String candidate) {
    return secureEquals(token, candidate) || secureEquals(previousToken, candidate);
  }

  private boolean secureEquals(String expected, String candidate) {
    if (expected.isBlank() || candidate == null) {
      return false;
    }
    return MessageDigest.isEqual(
        expected.getBytes(StandardCharsets.UTF_8), candidate.getBytes(StandardCharsets.UTF_8));
  }

  private String normalize(String value) {
    return value == null ? "" : value.trim();
  }
}

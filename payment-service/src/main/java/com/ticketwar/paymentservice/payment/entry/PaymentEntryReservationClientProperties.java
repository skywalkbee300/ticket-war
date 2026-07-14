package com.ticketwar.paymentservice.payment.entry;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Component
@ConfigurationProperties(prefix = "app.payment.entry.reservation-client")
public class PaymentEntryReservationClientProperties {

  private String baseUrl = "http://localhost:8080";
  private String token = "";
  private String tokenHeader = "X-Internal-Service-Token";

  public String getBaseUrl() {
    return baseUrl;
  }

  public void setBaseUrl(String baseUrl) {
    if (baseUrl != null && !baseUrl.isBlank()) {
      this.baseUrl = baseUrl.trim();
    }
  }

  public String getToken() {
    return token;
  }

  public void setToken(String token) {
    this.token = token == null ? "" : token.trim();
  }

  public String getTokenHeader() {
    return tokenHeader;
  }

  public void setTokenHeader(String tokenHeader) {
    if (tokenHeader != null && !tokenHeader.isBlank()) {
      this.tokenHeader = tokenHeader.trim();
    }
  }
}

package com.ticketwar.reservationservice.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.reservation.internal-api")
public class InternalApiTokenProperties {

  private String token = "";
  private String tokenHeader = "X-Internal-Service-Token";

  public String getToken() {
    return token;
  }

  public void setToken(String token) {
    this.token = token;
  }

  public String getTokenHeader() {
    return tokenHeader;
  }

  public void setTokenHeader(String tokenHeader) {
    this.tokenHeader = tokenHeader;
  }

  public boolean hasToken() {
    return token != null && !token.isBlank();
  }
}

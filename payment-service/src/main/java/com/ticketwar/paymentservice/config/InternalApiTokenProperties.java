package com.ticketwar.paymentservice.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.util.StringUtils;

@ConfigurationProperties(prefix = "app.payment.internal-api")
public class InternalApiTokenProperties {

  private String token = "";
  private String tokenHeader = "X-Internal-Service-Token";

  public boolean isEnabled() {
    return StringUtils.hasText(token);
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
    if (StringUtils.hasText(tokenHeader)) {
      this.tokenHeader = tokenHeader.trim();
    }
  }
}

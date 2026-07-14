package com.ticketwar.ticketservice.user;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Component
@ConfigurationProperties(prefix = "app.ticket.user-directory")
public class UserDirectoryClientProperties {

  private String baseUrl = "http://backend:8080";
  private String token = "";
  private String tokenHeader = "X-Internal-Service-Token";
  private Duration timeout = Duration.ofSeconds(3);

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

  public Duration getTimeout() {
    return timeout;
  }

  public void setTimeout(Duration timeout) {
    if (timeout != null && !timeout.isZero() && !timeout.isNegative()) {
      this.timeout =
          timeout.compareTo(Duration.ofSeconds(10)) > 0 ? Duration.ofSeconds(10) : timeout;
    }
  }
}

package com.ticketwar.notificationservice.config;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

@Component
@ConfigurationProperties(prefix = "app.notification.internal-api")
public class InternalApiTokenProperties {

  private String token = "";
  private String previousToken = "";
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

  public String getPreviousToken() {
    return previousToken;
  }

  public void setPreviousToken(String previousToken) {
    this.previousToken = previousToken == null ? "" : previousToken.trim();
  }

  public boolean matches(String candidate) {
    return secureEquals(token, candidate) || secureEquals(previousToken, candidate);
  }

  public String getTokenHeader() {
    return tokenHeader;
  }

  public void setTokenHeader(String tokenHeader) {
    if (StringUtils.hasText(tokenHeader)) {
      this.tokenHeader = tokenHeader.trim();
    }
  }

  private boolean secureEquals(String expected, String candidate) {
    if (!StringUtils.hasText(expected) || candidate == null) {
      return false;
    }
    return MessageDigest.isEqual(
        expected.getBytes(StandardCharsets.UTF_8), candidate.getBytes(StandardCharsets.UTF_8));
  }
}

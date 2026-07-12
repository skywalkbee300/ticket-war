package com.ticketwar.backend.integration.notificationservice;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

@Component
@ConfigurationProperties(prefix = "app.notification.service")
public class ExternalNotificationServiceProperties {

  private boolean preferenceSyncEnabled;
  private String baseUrl = "http://localhost:18081";
  private String internalApiToken = "";
  private String internalApiTokenHeader = "X-Internal-Service-Token";

  public boolean isPreferenceSyncEnabled() {
    return preferenceSyncEnabled;
  }

  public void setPreferenceSyncEnabled(boolean preferenceSyncEnabled) {
    this.preferenceSyncEnabled = preferenceSyncEnabled;
  }

  public String getBaseUrl() {
    return baseUrl;
  }

  public void setBaseUrl(String baseUrl) {
    if (StringUtils.hasText(baseUrl)) {
      this.baseUrl = baseUrl.trim();
    }
  }

  public String getInternalApiToken() {
    return internalApiToken;
  }

  public void setInternalApiToken(String internalApiToken) {
    this.internalApiToken = internalApiToken == null ? "" : internalApiToken.trim();
  }

  public String getInternalApiTokenHeader() {
    return internalApiTokenHeader;
  }

  public void setInternalApiTokenHeader(String internalApiTokenHeader) {
    if (StringUtils.hasText(internalApiTokenHeader)) {
      this.internalApiTokenHeader = internalApiTokenHeader.trim();
    }
  }

  public boolean hasInternalApiToken() {
    return StringUtils.hasText(internalApiToken);
  }
}

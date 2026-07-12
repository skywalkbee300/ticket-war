package com.ticketwar.backend.integration.reportingservice;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

@Component
@ConfigurationProperties(prefix = "app.reporting.service")
public class ExternalReportingServiceProperties {

  private boolean projectionSyncEnabled;
  private String baseUrl = "http://localhost:18082";
  private String internalApiToken = "";
  private String internalApiTokenHeader = "X-Internal-Service-Token";

  public boolean isProjectionSyncEnabled() {
    return projectionSyncEnabled;
  }

  public void setProjectionSyncEnabled(boolean projectionSyncEnabled) {
    this.projectionSyncEnabled = projectionSyncEnabled;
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

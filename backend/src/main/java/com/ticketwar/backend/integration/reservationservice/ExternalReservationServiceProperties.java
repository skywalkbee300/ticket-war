package com.ticketwar.backend.integration.reservationservice;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Component
@ConfigurationProperties(prefix = "app.reservation.service")
public class ExternalReservationServiceProperties {

  private String baseUrl = "http://reservation-service:18084";
  private String internalApiToken = "";
  private String internalApiTokenHeader = "X-Internal-Service-Token";

  public String getBaseUrl() {
    return baseUrl;
  }

  public void setBaseUrl(String baseUrl) {
    this.baseUrl = baseUrl;
  }

  public String getInternalApiToken() {
    return internalApiToken;
  }

  public void setInternalApiToken(String internalApiToken) {
    this.internalApiToken = internalApiToken;
  }

  public String getInternalApiTokenHeader() {
    return internalApiTokenHeader;
  }

  public void setInternalApiTokenHeader(String internalApiTokenHeader) {
    this.internalApiTokenHeader = internalApiTokenHeader;
  }

  public boolean hasInternalApiToken() {
    return internalApiToken != null && !internalApiToken.isBlank();
  }
}

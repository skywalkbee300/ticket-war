package com.ticketwar.backend.integration.notificationservice;

import org.slf4j.MDC;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

@Component
public class ExternalNotificationServiceClient {

  private final ExternalNotificationServiceProperties properties;
  private final RestClient restClient;

  public ExternalNotificationServiceClient(
      ExternalNotificationServiceProperties properties, RestClient.Builder restClientBuilder) {
    this.properties = properties;
    this.restClient = restClientBuilder.baseUrl(properties.getBaseUrl()).build();
  }

  public void syncPreference(Long userId, ExternalNotificationPreferenceSyncRequest request) {
    restClient
        .put()
        .uri("/internal/notifications/preferences/{userId}", userId)
        .headers(this::addInternalHeaders)
        .body(request)
        .retrieve()
        .toBodilessEntity();
  }

  public ExternalNotificationOperationalSummary getOperationalSummary() {
    return restClient
        .get()
        .uri("/internal/notifications/summary")
        .headers(this::addInternalHeaders)
        .retrieve()
        .body(ExternalNotificationOperationalSummary.class);
  }

  private void addInternalHeaders(HttpHeaders headers) {
    if (properties.hasInternalApiToken()) {
      headers.set(properties.getInternalApiTokenHeader(), properties.getInternalApiToken());
    }
    String traceId = MDC.get("traceId");
    if (traceId != null && !traceId.isBlank()) {
      headers.set("X-Trace-Id", traceId);
    }
  }
}

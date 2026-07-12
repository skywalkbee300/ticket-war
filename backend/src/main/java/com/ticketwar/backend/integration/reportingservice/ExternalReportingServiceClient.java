package com.ticketwar.backend.integration.reportingservice;

import org.slf4j.MDC;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

@Component
public class ExternalReportingServiceClient {

  private final ExternalReportingServiceProperties properties;
  private final RestClient restClient;

  public ExternalReportingServiceClient(
      ExternalReportingServiceProperties properties, RestClient.Builder restClientBuilder) {
    this.properties = properties;
    this.restClient = restClientBuilder.baseUrl(properties.getBaseUrl()).build();
  }

  public void syncGame(ExternalReportingGameProjectionRequest request) {
    restClient
        .post()
        .uri("/internal/reporting/projections/games")
        .headers(this::addInternalHeaders)
        .body(request)
        .retrieve()
        .toBodilessEntity();
  }

  public void syncSeats(ExternalReportingSeatProjectionRequest request) {
    restClient
        .post()
        .uri("/internal/reporting/projections/seats")
        .headers(this::addInternalHeaders)
        .body(request)
        .retrieve()
        .toBodilessEntity();
  }

  public void syncOperational(ExternalReportingOperationalProjectionRequest request) {
    restClient
        .put()
        .uri("/internal/reporting/projections/operational")
        .headers(this::addInternalHeaders)
        .body(request)
        .retrieve()
        .toBodilessEntity();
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

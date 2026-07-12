package com.ticketwar.backend.integration.reservationservice;

import org.slf4j.MDC;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

@Component
public class ExternalReservationServiceClient {

  private final ExternalReservationServiceProperties properties;
  private final RestClient restClient;

  public ExternalReservationServiceClient(
      ExternalReservationServiceProperties properties, RestClient.Builder restClientBuilder) {
    this.properties = properties;
    this.restClient = restClientBuilder.baseUrl(properties.getBaseUrl()).build();
  }

  public ExternalReservationSnapshotResponse getReservation(Long reservationId) {
    return restClient
        .get()
        .uri("/internal/reservations/{reservationId}", reservationId)
        .headers(this::addInternalHeaders)
        .retrieve()
        .body(ExternalReservationSnapshotResponse.class);
  }

  public ExternalReservationSnapshotResponse syncSnapshot(
      ExternalReservationSnapshotUpsertRequest request) {
    return restClient
        .post()
        .uri("/internal/reservations/snapshots")
        .headers(this::addInternalHeaders)
        .body(request)
        .retrieve()
        .body(ExternalReservationSnapshotResponse.class);
  }

  public ExternalReservationOperationResponse confirm(
      Long reservationId, ExternalReservationOperationRequest request) {
    return operation(reservationId, "confirm", request);
  }

  public ExternalReservationOperationResponse cancel(
      Long reservationId, ExternalReservationOperationRequest request) {
    return operation(reservationId, "cancel", request);
  }

  public ExternalReservationOperationResponse expire(
      Long reservationId, ExternalReservationOperationRequest request) {
    return operation(reservationId, "expire", request);
  }

  public ExternalReservationPaymentEventResponse handlePaymentEvent(
      ExternalReservationPaymentEventRequest request) {
    return restClient
        .post()
        .uri("/internal/reservations/payment-events")
        .headers(this::addInternalHeaders)
        .body(request)
        .retrieve()
        .body(ExternalReservationPaymentEventResponse.class);
  }

  private ExternalReservationOperationResponse operation(
      Long reservationId, String action, ExternalReservationOperationRequest request) {
    return restClient
        .post()
        .uri("/internal/reservations/{reservationId}/{action}", reservationId, action)
        .headers(this::addInternalHeaders)
        .body(request == null ? new ExternalReservationOperationRequest(null, null, null) : request)
        .retrieve()
        .body(ExternalReservationOperationResponse.class);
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

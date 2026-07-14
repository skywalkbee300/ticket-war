package com.ticketwar.backend.integration.ticketservice;

import org.slf4j.MDC;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

@Component
public class ExternalTicketServiceClient {

  private final ExternalTicketServiceProperties properties;
  private final RestClient restClient;

  public ExternalTicketServiceClient(
      ExternalTicketServiceProperties properties, RestClient.Builder restClientBuilder) {
    this.properties = properties;
    this.restClient = restClientBuilder.baseUrl(properties.getBaseUrl()).build();
  }

  public ExternalTicketSnapshotResponse getTicket(String ticketNumber) {
    return restClient
        .get()
        .uri("/internal/tickets/{ticketNumber}", ticketNumber)
        .headers(this::addInternalHeaders)
        .retrieve()
        .body(ExternalTicketSnapshotResponse.class);
  }

  public ExternalTicketOwnerProjectionList getTicketsByOwner(Long userId) {
    return restClient
        .get()
        .uri("/internal/tickets/by-owner/{userId}", userId)
        .headers(this::addInternalHeaders)
        .retrieve()
        .body(ExternalTicketOwnerProjectionList.class);
  }

  public ExternalTicketHistoryProjectionList getTicketsByReservationIds(
      java.util.List<Long> reservationIds) {
    return restClient
        .post()
        .uri("/internal/tickets/by-reservations")
        .headers(this::addInternalHeaders)
        .body(new ExternalTicketProjectionQueryRequest(reservationIds))
        .retrieve()
        .body(ExternalTicketHistoryProjectionList.class);
  }

  public ExternalTicketOperationResponse issue(ExternalTicketIssueRequest request) {
    return restClient
        .post()
        .uri("/internal/tickets/issue")
        .headers(this::addInternalHeaders)
        .body(request)
        .retrieve()
        .body(ExternalTicketOperationResponse.class);
  }

  public ExternalTicketOperationResponse cancel(
      String ticketNumber, ExternalTicketOperationRequest request) {
    return operation(ticketNumber, "cancel", request);
  }

  public ExternalTicketOperationResponse cancelByPaymentRequestId(
      String paymentRequestId, ExternalTicketOperationRequest request) {
    return restClient
        .post()
        .uri("/internal/tickets/by-payment/{paymentRequestId}/cancel", paymentRequestId)
        .headers(this::addInternalHeaders)
        .body(
            request == null ? new ExternalTicketOperationRequest(null, null, null, null) : request)
        .retrieve()
        .body(ExternalTicketOperationResponse.class);
  }

  public ExternalTicketOperationResponse checkIn(
      String ticketNumber, ExternalTicketOperationRequest request) {
    return operation(ticketNumber, "check-in", request);
  }

  public ExternalTicketVerifyResponse verifyAndCheckIn(ExternalTicketVerifyRequest request) {
    return restClient
        .post()
        .uri("/internal/tickets/verify")
        .headers(this::addInternalHeaders)
        .body(request)
        .retrieve()
        .body(ExternalTicketVerifyResponse.class);
  }

  private ExternalTicketOperationResponse operation(
      String ticketNumber, String action, ExternalTicketOperationRequest request) {
    return restClient
        .post()
        .uri("/internal/tickets/{ticketNumber}/{action}", ticketNumber, action)
        .headers(this::addInternalHeaders)
        .body(
            request == null ? new ExternalTicketOperationRequest(null, null, null, null) : request)
        .retrieve()
        .body(ExternalTicketOperationResponse.class);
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

package com.ticketwar.backend.integration.paymentservice;

import org.slf4j.MDC;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

@Component
public class ExternalPaymentServiceClient {

  private final ExternalPaymentServiceProperties properties;
  private final RestClient restClient;

  public ExternalPaymentServiceClient(
      ExternalPaymentServiceProperties properties, RestClient.Builder restClientBuilder) {
    this.properties = properties;
    this.restClient = restClientBuilder.baseUrl(properties.getBaseUrl()).build();
  }

  public ExternalPaymentSnapshotResponse getPayment(String paymentRequestId) {
    return restClient
        .get()
        .uri("/internal/payments/{paymentRequestId}", paymentRequestId)
        .headers(this::addInternalHeaders)
        .retrieve()
        .body(ExternalPaymentSnapshotResponse.class);
  }

  public ExternalPaymentSnapshotResponse syncSnapshot(
      ExternalPaymentSnapshotUpsertRequest request) {
    return restClient
        .post()
        .uri("/internal/payments/snapshots")
        .headers(this::addInternalHeaders)
        .body(request)
        .retrieve()
        .body(ExternalPaymentSnapshotResponse.class);
  }

  public ExternalPaymentOperationResponse succeed(
      String paymentRequestId, ExternalPaymentOperationRequest request) {
    return operation(paymentRequestId, "succeed", request);
  }

  public ExternalPaymentOperationResponse fail(
      String paymentRequestId, ExternalPaymentOperationRequest request) {
    return operation(paymentRequestId, "fail", request);
  }

  public ExternalPaymentOperationResponse cancel(
      String paymentRequestId, ExternalPaymentOperationRequest request) {
    return operation(paymentRequestId, "cancel", request);
  }

  public ExternalPaymentOperationResponse refund(
      String paymentRequestId, ExternalPaymentOperationRequest request) {
    return operation(paymentRequestId, "refund", request);
  }

  private ExternalPaymentOperationResponse operation(
      String paymentRequestId, String action, ExternalPaymentOperationRequest request) {
    return restClient
        .post()
        .uri("/internal/payments/{paymentRequestId}/{action}", paymentRequestId, action)
        .headers(this::addInternalHeaders)
        .body(request == null ? new ExternalPaymentOperationRequest(null, null, null) : request)
        .retrieve()
        .body(ExternalPaymentOperationResponse.class);
  }

  public ExternalPaymentWebhookResponse handleWebhook(ExternalPaymentWebhookRequest request) {
    return restClient
        .post()
        .uri("/internal/payments/webhooks")
        .headers(this::addInternalHeaders)
        .body(request)
        .retrieve()
        .body(ExternalPaymentWebhookResponse.class);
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

package com.ticketwar.backend.msa.ops;

import com.ticketwar.backend.global.exception.BusinessException;
import com.ticketwar.backend.global.exception.CommonErrorCode;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import org.slf4j.MDC;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

@Component
public class MsaKafkaFailedEventClient {

  private final MsaKafkaOpsProperties properties;
  private final RestClient.Builder restClientBuilder;

  public MsaKafkaFailedEventClient(
      MsaKafkaOpsProperties properties, RestClient.Builder restClientBuilder) {
    this.properties = properties;
    this.restClientBuilder = restClientBuilder;
  }

  public FailedEventAggregation fetchFailedEvents(int limit) {
    List<FailedEventItem> items = new ArrayList<>();
    List<ServiceFailure> unavailableServices = new ArrayList<>();
    if (!properties.isEnabled()) {
      return new FailedEventAggregation(items, unavailableServices);
    }

    for (MsaKafkaOpsProperties.ServiceTarget target : properties.getServices()) {
      if (!target.isUsable()) {
        unavailableServices.add(
            new ServiceFailure(target.getName(), "Service target is incomplete."));
        continue;
      }
      try {
        FailedEventListResponse response =
            client(target)
                .get()
                .uri("/internal/kafka/failed-events?status=FAILED&limit={limit}", limit)
                .headers(headers -> addHeaders(headers, target))
                .retrieve()
                .body(FailedEventListResponse.class);
        if (response != null && response.items() != null) {
          response.items().stream()
              .map(item -> item.withService(target.getName()))
              .forEach(items::add);
        }
      } catch (RuntimeException exception) {
        unavailableServices.add(new ServiceFailure(target.getName(), safeMessage(exception)));
      }
    }
    return new FailedEventAggregation(items, unavailableServices);
  }

  public RetryResponse retry(String serviceName, long failedEventId) {
    MsaKafkaOpsProperties.ServiceTarget target =
        properties.getServices().stream()
            .filter(candidate -> serviceName.equals(candidate.getName()))
            .filter(MsaKafkaOpsProperties.ServiceTarget::isUsable)
            .findFirst()
            .orElseThrow(() -> new BusinessException(CommonErrorCode.INVALID_REQUEST));

    try {
      RetryResponse response =
          client(target)
              .post()
              .uri("/internal/kafka/failed-events/{failedEventId}/retry", failedEventId)
              .headers(headers -> addHeaders(headers, target))
              .retrieve()
              .body(RetryResponse.class);
      if (response == null) {
        throw new BusinessException(CommonErrorCode.UPSTREAM_SERVICE_UNAVAILABLE);
      }
      return response;
    } catch (RestClientResponseException exception) {
      if (exception.getStatusCode().value() == 404) {
        throw new BusinessException(CommonErrorCode.NOT_FOUND);
      }
      throw new BusinessException(CommonErrorCode.UPSTREAM_SERVICE_UNAVAILABLE);
    } catch (RestClientException exception) {
      throw new BusinessException(CommonErrorCode.UPSTREAM_SERVICE_UNAVAILABLE);
    }
  }

  private RestClient client(MsaKafkaOpsProperties.ServiceTarget target) {
    return restClientBuilder.clone().baseUrl(target.getBaseUrl()).build();
  }

  private void addHeaders(HttpHeaders headers, MsaKafkaOpsProperties.ServiceTarget target) {
    headers.set(target.getTokenHeader(), target.getToken());
    String traceId = MDC.get("traceId");
    if (traceId != null && !traceId.isBlank()) {
      headers.set("X-Trace-Id", traceId);
    }
  }

  private String safeMessage(RuntimeException exception) {
    if (exception instanceof RestClientResponseException responseException) {
      return "Upstream returned HTTP " + responseException.getStatusCode().value() + ".";
    }
    return "Service is unavailable.";
  }

  public record FailedEventAggregation(
      List<FailedEventItem> items, List<ServiceFailure> unavailableServices) {}

  public record FailedEventListResponse(List<FailedEventItem> items) {}

  public record FailedEventItem(
      String serviceName,
      Long id,
      String eventId,
      String eventType,
      String aggregateType,
      String aggregateId,
      String consumerName,
      String status,
      String traceId,
      String errorMessage,
      Integer failureCount,
      Integer retryCount,
      OffsetDateTime lastFailedAt,
      OffsetDateTime lastRetriedAt,
      OffsetDateTime resolvedAt,
      OffsetDateTime updatedAt) {

    FailedEventItem withService(String serviceName) {
      return new FailedEventItem(
          serviceName,
          id,
          eventId,
          eventType,
          aggregateType,
          aggregateId,
          consumerName,
          status,
          traceId,
          errorMessage,
          failureCount,
          retryCount,
          lastFailedAt,
          lastRetriedAt,
          resolvedAt,
          updatedAt);
    }
  }

  public record ServiceFailure(String serviceName, String reason) {}

  public record RetryResponse(
      Long failedEventId,
      String eventId,
      String consumerName,
      String status,
      boolean processed,
      String message) {}
}

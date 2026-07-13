package com.ticketwar.backend.msa.ops;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import com.ticketwar.backend.global.exception.BusinessException;
import com.ticketwar.backend.global.exception.CommonErrorCode;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

class MsaKafkaFailedEventClientTest {

  @Test
  void fetchFailedEvents_shouldAddOwningServiceAndInternalToken() {
    MsaKafkaOpsProperties properties = new MsaKafkaOpsProperties();
    properties.setEnabled(true);
    MsaKafkaOpsProperties.ServiceTarget target = new MsaKafkaOpsProperties.ServiceTarget();
    target.setName("reservation-service");
    target.setBaseUrl("http://reservation-service");
    target.setToken("secret-token");
    properties.setServices(List.of(target));

    RestClient.Builder builder = RestClient.builder();
    MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
    server
        .expect(
            requestTo(
                "http://reservation-service/internal/kafka/failed-events?status=FAILED&limit=20"))
        .andExpect(header("X-Internal-Service-Token", "secret-token"))
        .andRespond(
            withSuccess(
                """
                {"items":[{"id":9,"eventId":"evt-9","eventType":"payment.succeeded.v1",
                "consumerName":"reservation-service","status":"FAILED","failureCount":1,
                "retryCount":0}]}
                """,
                MediaType.APPLICATION_JSON));

    MsaKafkaFailedEventClient client = new MsaKafkaFailedEventClient(properties, builder);
    MsaKafkaFailedEventClient.FailedEventAggregation result = client.fetchFailedEvents(20);

    assertEquals(1, result.items().size());
    assertEquals("reservation-service", result.items().getFirst().serviceName());
    assertEquals("evt-9", result.items().getFirst().eventId());
    assertTrue(result.unavailableServices().isEmpty());
    server.verify();
  }

  @Test
  void retry_shouldReturnInvalidRequestForUnknownService() {
    MsaKafkaOpsProperties properties = new MsaKafkaOpsProperties();
    properties.setServices(List.of());
    MsaKafkaFailedEventClient client =
        new MsaKafkaFailedEventClient(properties, RestClient.builder());

    BusinessException exception =
        assertThrows(BusinessException.class, () -> client.retry("unknown-service", 1L));

    assertEquals(CommonErrorCode.INVALID_REQUEST, exception.getErrorCode());
  }

  @Test
  void retry_shouldReturnConsumerRetryResult() {
    MsaKafkaOpsProperties properties = new MsaKafkaOpsProperties();
    MsaKafkaOpsProperties.ServiceTarget target = target("ticket-service", "http://ticket-service");
    properties.setServices(List.of(target));
    RestClient.Builder builder = RestClient.builder();
    MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
    server
        .expect(requestTo("http://ticket-service/internal/kafka/failed-events/3/retry"))
        .andExpect(header("X-Internal-Service-Token", "secret-token"))
        .andRespond(
            withSuccess(
                """
                {"failedEventId":3,"eventId":"evt-3","consumerName":"ticket-service",
                "status":"RESOLVED","processed":true,"message":"Retry processed."}
                """,
                MediaType.APPLICATION_JSON));

    MsaKafkaFailedEventClient.RetryResponse response =
        new MsaKafkaFailedEventClient(properties, builder).retry("ticket-service", 3L);

    assertEquals("RESOLVED", response.status());
    assertTrue(response.processed());
    server.verify();
  }

  @Test
  void retry_shouldMapMissingFailedEventToNotFound() {
    MsaKafkaOpsProperties properties = new MsaKafkaOpsProperties();
    properties.setServices(List.of(target("ticket-service", "http://ticket-service")));
    RestClient.Builder builder = RestClient.builder();
    MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
    server
        .expect(requestTo("http://ticket-service/internal/kafka/failed-events/404/retry"))
        .andRespond(withStatus(HttpStatus.NOT_FOUND));

    BusinessException exception =
        assertThrows(
            BusinessException.class,
            () -> new MsaKafkaFailedEventClient(properties, builder).retry("ticket-service", 404L));

    assertEquals(CommonErrorCode.NOT_FOUND, exception.getErrorCode());
    server.verify();
  }

  @Test
  void fetchFailedEvents_shouldExposeIncompleteTargetWithoutFailingRequest() {
    MsaKafkaOpsProperties properties = new MsaKafkaOpsProperties();
    properties.setEnabled(true);
    MsaKafkaOpsProperties.ServiceTarget target = new MsaKafkaOpsProperties.ServiceTarget();
    target.setName("reporting-service");
    properties.setServices(List.of(target));

    MsaKafkaFailedEventClient.FailedEventAggregation response =
        new MsaKafkaFailedEventClient(properties, RestClient.builder()).fetchFailedEvents(10);

    assertTrue(response.items().isEmpty());
    assertEquals("reporting-service", response.unavailableServices().getFirst().serviceName());
  }

  @Test
  void fetchFailedEvents_shouldSanitizeUpstreamHttpFailure() {
    MsaKafkaOpsProperties properties = new MsaKafkaOpsProperties();
    properties.setEnabled(true);
    properties.setServices(List.of(target("reporting-service", "http://reporting-service")));
    RestClient.Builder builder = RestClient.builder();
    MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
    server
        .expect(
            requestTo(
                "http://reporting-service/internal/kafka/failed-events?status=FAILED&limit=10"))
        .andRespond(withStatus(HttpStatus.INTERNAL_SERVER_ERROR));

    MsaKafkaFailedEventClient.FailedEventAggregation response =
        new MsaKafkaFailedEventClient(properties, builder).fetchFailedEvents(10);

    assertEquals("Upstream returned HTTP 500.", response.unavailableServices().getFirst().reason());
    server.verify();
  }

  private MsaKafkaOpsProperties.ServiceTarget target(String name, String baseUrl) {
    MsaKafkaOpsProperties.ServiceTarget target = new MsaKafkaOpsProperties.ServiceTarget();
    target.setName(name);
    target.setBaseUrl(baseUrl);
    target.setToken("secret-token");
    return target;
  }

  private static void assertTrue(boolean value) {
    org.junit.jupiter.api.Assertions.assertTrue(value);
  }
}

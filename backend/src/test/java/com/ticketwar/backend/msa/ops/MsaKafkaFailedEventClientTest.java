package com.ticketwar.backend.msa.ops;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import com.ticketwar.backend.global.exception.BusinessException;
import com.ticketwar.backend.global.exception.CommonErrorCode;
import java.util.List;
import org.junit.jupiter.api.Test;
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

  private static void assertTrue(boolean value) {
    org.junit.jupiter.api.Assertions.assertTrue(value);
  }
}

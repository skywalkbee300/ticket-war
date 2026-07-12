package com.ticketwar.backend.integration.reportingservice;

import static org.springframework.test.web.client.ExpectedCount.once;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withNoContent;

import java.time.OffsetDateTime;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.http.HttpMethod;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

class ExternalReportingServiceClientTest {

  private MockRestServiceServer server;
  private ExternalReportingServiceClient client;

  @BeforeEach
  void setUp() {
    ExternalReportingServiceProperties properties = new ExternalReportingServiceProperties();
    properties.setBaseUrl("http://reporting-service:18082");
    properties.setInternalApiToken("reporting-token");
    RestClient.Builder builder = RestClient.builder();
    server = MockRestServiceServer.bindTo(builder).build();
    client = new ExternalReportingServiceClient(properties, builder);
    MDC.put("traceId", "trace-239");
  }

  @AfterEach
  void tearDown() {
    MDC.clear();
  }

  @Test
  void syncGame_shouldSendScopedTokenAndTraceId() {
    server
        .expect(
            once(),
            requestTo("http://reporting-service:18082/internal/reporting/projections/games"))
        .andExpect(method(HttpMethod.POST))
        .andExpect(header("X-Internal-Service-Token", "reporting-token"))
        .andExpect(header("X-Trace-Id", "trace-239"))
        .andRespond(withNoContent());

    client.syncGame(
        new ExternalReportingGameProjectionRequest(
            1L,
            "두산",
            "LG",
            "잠실 야구장",
            OffsetDateTime.parse("2026-07-20T18:30:00+09:00"),
            "SCHEDULED",
            10080L,
            10L,
            OffsetDateTime.parse("2026-07-12T20:00:00+09:00")));

    server.verify();
  }

  @Test
  void syncSeats_shouldSendProjectionBatch() {
    server
        .expect(
            once(),
            requestTo("http://reporting-service:18082/internal/reporting/projections/seats"))
        .andExpect(method(HttpMethod.POST))
        .andExpect(header("X-Internal-Service-Token", "reporting-token"))
        .andRespond(withNoContent());

    client.syncSeats(
        new ExternalReportingSeatProjectionRequest(
            List.of(
                new ExternalReportingSeatProjectionItem(
                    10L,
                    1L,
                    "R",
                    "AVAILABLE",
                    OffsetDateTime.parse("2026-07-12T20:00:00+09:00")))));

    server.verify();
  }
}

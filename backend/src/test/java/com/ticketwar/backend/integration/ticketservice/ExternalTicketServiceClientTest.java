package com.ticketwar.backend.integration.ticketservice;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.client.ExpectedCount.once;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

class ExternalTicketServiceClientTest {

  @Test
  void getTicket_shouldCallTicketServiceWithInternalTokenHeader() {
    RestClient.Builder builder = RestClient.builder();
    MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
    ExternalTicketServiceClient client = new ExternalTicketServiceClient(properties(), builder);

    server
        .expect(once(), requestTo("http://ticket-service:18085/internal/tickets/TW-1"))
        .andExpect(method(HttpMethod.GET))
        .andExpect(header("X-Internal-Service-Token", "ticket-token"))
        .andRespond(
            withSuccess(
                """
                {
                  "ticketId":1,
                  "reservationId":10,
                  "paymentId":20,
                  "ticketNumber":"TW-1",
                  "status":"ISSUED",
                  "userId":30,
                  "ownerUserId":30,
                  "gameId":40,
                  "seatId":50,
                  "deliveryMethod":"MOBILE_QR"
                }
                """,
                MediaType.APPLICATION_JSON));

    ExternalTicketSnapshotResponse response = client.getTicket("TW-1");

    assertThat(response.ticketNumber()).isEqualTo("TW-1");
    assertThat(response.status()).isEqualTo("ISSUED");
    server.verify();
  }

  @Test
  void getTicketsByOwner_shouldCallTicketOwnerProjectionEndpoint() {
    RestClient.Builder builder = RestClient.builder();
    MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
    ExternalTicketServiceClient client = new ExternalTicketServiceClient(properties(), builder);

    server
        .expect(once(), requestTo("http://ticket-service:18085/internal/tickets/by-owner/30"))
        .andExpect(method(HttpMethod.GET))
        .andExpect(header("X-Internal-Service-Token", "ticket-token"))
        .andRespond(
            withSuccess(
                """
                {
                  "tickets":[{
                    "ticketNumber":"TW-1",
                    "gameId":40,
                    "bookingChannel":"SEASON_TICKET",
                    "deliveryMethod":"MOBILE_QR",
                    "status":"ISSUED"
                  }]
                }
                """,
                MediaType.APPLICATION_JSON));

    ExternalTicketOwnerProjectionList response = client.getTicketsByOwner(30L);

    assertThat(response.tickets())
        .singleElement()
        .satisfies(ticket -> assertThat(ticket.bookingChannel()).isEqualTo("SEASON_TICKET"));
    server.verify();
  }

  @Test
  void getTicketsByReservationIds_shouldPostBatchProjectionRequest() {
    RestClient.Builder builder = RestClient.builder();
    MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
    ExternalTicketServiceClient client = new ExternalTicketServiceClient(properties(), builder);

    server
        .expect(once(), requestTo("http://ticket-service:18085/internal/tickets/by-reservations"))
        .andExpect(method(HttpMethod.POST))
        .andExpect(header("X-Internal-Service-Token", "ticket-token"))
        .andRespond(
            withSuccess(
                """
                {
                  "tickets":[{
                    "reservationId":10,
                    "ticketNumber":"TW-1",
                    "status":"ISSUED"
                  }]
                }
                """,
                MediaType.APPLICATION_JSON));

    ExternalTicketHistoryProjectionList response =
        client.getTicketsByReservationIds(java.util.List.of(10L));

    assertThat(response.tickets())
        .singleElement()
        .satisfies(ticket -> assertThat(ticket.reservationId()).isEqualTo(10L));
    server.verify();
  }

  @Test
  void issue_shouldPostIssueRequest() {
    RestClient.Builder builder = RestClient.builder();
    MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
    ExternalTicketServiceClient client = new ExternalTicketServiceClient(properties(), builder);

    server
        .expect(once(), requestTo("http://ticket-service:18085/internal/tickets/issue"))
        .andExpect(method(HttpMethod.POST))
        .andExpect(header("X-Internal-Service-Token", "ticket-token"))
        .andRespond(
            withSuccess(
                """
                {
                  "ticketId":1,
                  "ticketNumber":"TW-1",
                  "reservationId":10,
                  "paymentId":20,
                  "status":"ISSUED",
                  "applied":true,
                  "duplicate":false
                }
                """,
                MediaType.APPLICATION_JSON));

    ExternalTicketOperationResponse response =
        client.issue(
            new ExternalTicketIssueRequest(
                "evt-1",
                "pay_1",
                10L,
                20L,
                30L,
                40L,
                50L,
                "CONFIRMED",
                "SUCCESS",
                "MOBILE_QR",
                "ONLINE",
                "GENERAL",
                null));

    assertThat(response.applied()).isTrue();
    assertThat(response.status()).isEqualTo("ISSUED");
    server.verify();
  }

  @Test
  void cancelByPaymentRequestId_shouldPostPaymentScopedCancelRequest() {
    RestClient.Builder builder = RestClient.builder();
    MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
    ExternalTicketServiceClient client = new ExternalTicketServiceClient(properties(), builder);

    server
        .expect(
            once(),
            requestTo("http://ticket-service:18085/internal/tickets/by-payment/pay_1/cancel"))
        .andExpect(method(HttpMethod.POST))
        .andExpect(header("X-Internal-Service-Token", "ticket-token"))
        .andRespond(
            withSuccess(
                """
                {
                  "ticketId":1,
                  "ticketNumber":"TW-1",
                  "reservationId":10,
                  "paymentId":20,
                  "status":"CANCELLED",
                  "applied":true,
                  "duplicate":false
                }
                """,
                MediaType.APPLICATION_JSON));

    ExternalTicketOperationResponse response =
        client.cancelByPaymentRequestId(
            "pay_1", new ExternalTicketOperationRequest("evt-2", "refund", 99L, null));

    assertThat(response.applied()).isTrue();
    assertThat(response.status()).isEqualTo("CANCELLED");
    server.verify();
  }

  @Test
  void verifyAndCheckIn_shouldPostSignedQrToTicketService() {
    RestClient.Builder builder = RestClient.builder();
    MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
    ExternalTicketServiceClient client = new ExternalTicketServiceClient(properties(), builder);

    server
        .expect(once(), requestTo("http://ticket-service:18085/internal/tickets/verify"))
        .andExpect(method(HttpMethod.POST))
        .andExpect(header("X-Internal-Service-Token", "ticket-token"))
        .andRespond(
            withSuccess(
                """
                {
                  "ticketNumber":"TW-1",
                  "verified":true,
                  "status":"CHECKED_IN",
                  "gameId":40,
                  "seatId":50,
                  "gate":"GATE-A",
                  "checkedInAt":"2026-07-13T10:00:00+09:00"
                }
                """,
                MediaType.APPLICATION_JSON));

    ExternalTicketVerifyResponse response =
        client.verifyAndCheckIn(new ExternalTicketVerifyRequest("qr-token", 99L, "GATE-A"));

    assertThat(response.verified()).isTrue();
    assertThat(response.status()).isEqualTo("CHECKED_IN");
    server.verify();
  }

  private ExternalTicketServiceProperties properties() {
    ExternalTicketServiceProperties properties = new ExternalTicketServiceProperties();
    properties.setBaseUrl("http://ticket-service:18085");
    properties.setInternalApiToken("ticket-token");
    properties.setInternalApiTokenHeader("X-Internal-Service-Token");
    return properties;
  }
}

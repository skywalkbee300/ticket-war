package com.ticketwar.backend.integration.reservationservice;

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

class ExternalReservationServiceClientTest {

  @Test
  void getReservation_shouldCallReservationServiceWithInternalTokenHeader() {
    RestClient.Builder builder = RestClient.builder();
    MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
    ExternalReservationServiceClient client =
        new ExternalReservationServiceClient(properties(), builder);

    server
        .expect(once(), requestTo("http://reservation-service:18084/internal/reservations/10"))
        .andExpect(method(HttpMethod.GET))
        .andExpect(header("X-Internal-Service-Token", "reservation-token"))
        .andRespond(
            withSuccess(
                """
                {
                  "reservationId":10,
                  "userId":20,
                  "gameId":30,
                  "seatId":40,
                  "status":"CONFIRMED",
                  "seatStatus":"BOOKED",
                  "bookingChannel":"ONLINE",
                  "deliveryMethod":"MOBILE_QR"
                }
                """,
                MediaType.APPLICATION_JSON));

    ExternalReservationSnapshotResponse response = client.getReservation(10L);

    assertThat(response.reservationId()).isEqualTo(10L);
    assertThat(response.status()).isEqualTo("CONFIRMED");
    assertThat(response.seatStatus()).isEqualTo("BOOKED");
    server.verify();
  }

  @Test
  void handlePaymentEvent_shouldPostPaymentEvent() {
    RestClient.Builder builder = RestClient.builder();
    MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
    ExternalReservationServiceClient client =
        new ExternalReservationServiceClient(properties(), builder);

    server
        .expect(
            once(),
            requestTo("http://reservation-service:18084/internal/reservations/payment-events"))
        .andExpect(method(HttpMethod.POST))
        .andExpect(header("X-Internal-Service-Token", "reservation-token"))
        .andRespond(
            withSuccess(
                """
                {
                  "eventId":"evt-1",
                  "eventType":"payment.succeeded.v1",
                  "paymentRequestId":"pay_1",
                  "reservationId":10,
                  "status":"CONFIRMED",
                  "applied":true,
                  "duplicate":false
                }
                """,
                MediaType.APPLICATION_JSON));

    ExternalReservationPaymentEventResponse response =
        client.handlePaymentEvent(
            new ExternalReservationPaymentEventRequest(
                "evt-1", "payment.succeeded.v1", "pay_1", 10L, null));

    assertThat(response.applied()).isTrue();
    assertThat(response.status()).isEqualTo("CONFIRMED");
    server.verify();
  }

  private ExternalReservationServiceProperties properties() {
    ExternalReservationServiceProperties properties = new ExternalReservationServiceProperties();
    properties.setBaseUrl("http://reservation-service:18084");
    properties.setInternalApiToken("reservation-token");
    properties.setInternalApiTokenHeader("X-Internal-Service-Token");
    return properties;
  }
}

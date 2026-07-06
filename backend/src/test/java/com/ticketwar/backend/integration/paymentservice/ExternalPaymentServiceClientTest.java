package com.ticketwar.backend.integration.paymentservice;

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

class ExternalPaymentServiceClientTest {

  @Test
  void getPayment_shouldCallPaymentServiceWithInternalTokenHeader() {
    RestClient.Builder builder = RestClient.builder();
    MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
    ExternalPaymentServiceProperties properties = properties();
    ExternalPaymentServiceClient client = new ExternalPaymentServiceClient(properties, builder);

    server
        .expect(once(), requestTo("http://payment-service:18083/internal/payments/pay_1"))
        .andExpect(method(HttpMethod.GET))
        .andExpect(header("X-Internal-Service-Token", "payment-token"))
        .andRespond(
            withSuccess(
                """
                {
                  "paymentRequestId":"pay_1",
                  "reservationId":10,
                  "gameId":20,
                  "seatId":30,
                  "userId":40,
                  "amount":12000,
                  "status":"SUCCESS",
                  "providerCode":"TICKET_WAR_SANDBOX",
                  "paymentMethodType":"CARD"
                }
                """,
                MediaType.APPLICATION_JSON));

    ExternalPaymentSnapshotResponse response = client.getPayment("pay_1");

    assertThat(response.paymentRequestId()).isEqualTo("pay_1");
    assertThat(response.status()).isEqualTo("SUCCESS");
    assertThat(response.amount()).isEqualTo(12000);
    server.verify();
  }

  @Test
  void succeed_shouldPostOperationRequest() {
    RestClient.Builder builder = RestClient.builder();
    MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
    ExternalPaymentServiceClient client = new ExternalPaymentServiceClient(properties(), builder);

    server
        .expect(once(), requestTo("http://payment-service:18083/internal/payments/pay_1/succeed"))
        .andExpect(method(HttpMethod.POST))
        .andExpect(header("X-Internal-Service-Token", "payment-token"))
        .andRespond(
            withSuccess(
                """
                {
                  "paymentRequestId":"pay_1",
                  "reservationId":10,
                  "status":"SUCCESS",
                  "applied":true,
                  "duplicate":false
                }
                """,
                MediaType.APPLICATION_JSON));

    ExternalPaymentOperationResponse response =
        client.succeed(
            "pay_1",
            new ExternalPaymentOperationRequest(
                "evt-1",
                null,
                new ExternalPaymentProviderMetadataRequest(
                    "TICKET_WAR_SANDBOX", "pg-1", "CARD", "신용카드", null, null, null, null, null)));

    assertThat(response.applied()).isTrue();
    assertThat(response.status()).isEqualTo("SUCCESS");
    server.verify();
  }

  @Test
  void handleWebhook_shouldPostWebhookRequestWithTypedResponse() {
    RestClient.Builder builder = RestClient.builder();
    MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
    ExternalPaymentServiceClient client = new ExternalPaymentServiceClient(properties(), builder);

    server
        .expect(once(), requestTo("http://payment-service:18083/internal/payments/webhooks"))
        .andExpect(method(HttpMethod.POST))
        .andExpect(header("X-Internal-Service-Token", "payment-token"))
        .andRespond(
            withSuccess(
                """
                {
                  "eventId":"evt-1",
                  "paymentRequestId":"pay_1",
                  "eventType":"PAYMENT_SUCCEEDED",
                  "applied":true,
                  "duplicate":false,
                  "paymentStatus":"SUCCESS"
                }
                """,
                MediaType.APPLICATION_JSON));

    ExternalPaymentWebhookResponse response =
        client.handleWebhook(
            new ExternalPaymentWebhookRequest(
                "evt-1",
                "pay_1",
                "PAYMENT_SUCCEEDED",
                null,
                new ExternalPaymentProviderMetadataRequest(
                    "TICKET_WAR_SANDBOX", "pg-1", "CARD", "신용카드", null, null, null, null, null)));

    assertThat(response.applied()).isTrue();
    assertThat(response.paymentStatus()).isEqualTo("SUCCESS");
    server.verify();
  }

  private ExternalPaymentServiceProperties properties() {
    ExternalPaymentServiceProperties properties = new ExternalPaymentServiceProperties();
    properties.setBaseUrl("http://payment-service:18083");
    properties.setInternalApiToken("payment-token");
    properties.setInternalApiTokenHeader("X-Internal-Service-Token");
    return properties;
  }
}

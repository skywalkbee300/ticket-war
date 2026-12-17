package com.ticketwar.paymentservice.payment.toss;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.*;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;
import org.springframework.web.server.ResponseStatusException;

class TossApiClientTest {
  private MockRestServiceServer server;
  private TossApiClient client;

  @BeforeEach
  void setup() {
    var properties = new TossProperties();
    properties.setClientKey("test_gck_unit");
    properties.setSecretKey("test_gsk_unit");
    var builder = RestClient.builder().baseUrl("https://api.tosspayments.com");
    server = MockRestServiceServer.bindTo(builder).build();
    client = new TossApiClient(properties, builder.build());
  }

  @Test
  void approvalSendsServerAmountAuthenticationAndIdempotencyKey() {
    server
        .expect(requestTo("https://api.tosspayments.com/v1/payments/confirm"))
        .andExpect(method(HttpMethod.POST))
        .andExpect(
            header(
                "Authorization",
                "Basic "
                    + Base64.getEncoder()
                        .encodeToString("test_gsk_unit:".getBytes(StandardCharsets.UTF_8))))
        .andExpect(header("Idempotency-Key", "confirm-order_1"))
        .andExpect(
            content().json("{\"paymentKey\":\"key\",\"orderId\":\"order_1\",\"amount\":12000}"))
        .andRespond(withSuccess("{\"status\":\"DONE\"}", MediaType.APPLICATION_JSON));
    assertThat(client.confirm("key", "order_1", 12000).path("status").asText()).isEqualTo("DONE");
    server.verify();
  }

  @Test
  void cancellationIsFullOrderAndUsesStableIdempotencyKey() {
    server
        .expect(requestTo("https://api.tosspayments.com/v1/payments/key/cancel"))
        .andExpect(method(HttpMethod.POST))
        .andExpect(header("Idempotency-Key", "cancel-order_1"))
        .andExpect(content().json("{\"cancelReason\":\"User cancellation\"}"))
        .andRespond(
            withSuccess(
                "{\"status\":\"CANCELED\",\"balanceAmount\":0}", MediaType.APPLICATION_JSON));
    assertThat(client.cancel("key", "order_1", "User cancellation").path("balanceAmount").asInt())
        .isZero();
    server.verify();
  }

  @Test
  void lookupUsesAuthenticatedGet() {
    server
        .expect(requestTo("https://api.tosspayments.com/v1/payments/key"))
        .andExpect(method(HttpMethod.GET))
        .andExpect(header("Authorization", "Basic dGVzdF9nc2tfdW5pdDo="))
        .andRespond(withSuccess("{\"status\":\"IN_PROGRESS\"}", MediaType.APPLICATION_JSON));
    assertThat(client.lookup("key").path("status").asText()).isEqualTo("IN_PROGRESS");
    server.verify();
  }

  @Test
  void rejectionDoesNotExposeProviderResponseOrCredentials() {
    server
        .expect(requestTo("https://api.tosspayments.com/v1/payments/confirm"))
        .andRespond(withStatus(HttpStatus.BAD_REQUEST).body("private provider response"));
    assertThatThrownBy(() -> client.confirm("key", "order_1", 12000))
        .isInstanceOf(ResponseStatusException.class)
        .hasMessageContaining("409")
        .hasMessageNotContaining("private provider response")
        .hasMessageNotContaining("test_gsk_unit");
    server.verify();
  }

  @Test
  void invalidProviderJsonFailsClosed() {
    server
        .expect(requestTo("https://api.tosspayments.com/v1/payments/key"))
        .andRespond(withSuccess("invalid-json", MediaType.APPLICATION_JSON));
    assertThatThrownBy(() -> client.lookup("key"))
        .isInstanceOf(ResponseStatusException.class)
        .hasMessageContaining("502");
    server.verify();
  }
}

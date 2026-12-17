package com.ticketwar.paymentservice.payment.toss;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Base64;
import java.util.Map;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.server.ResponseStatusException;

@Component
public class TossApiClient {
  private final TossProperties properties;
  private final RestClient client;

  @Autowired
  public TossApiClient(TossProperties properties) {
    this(properties, defaultClient());
  }

  TossApiClient(TossProperties properties, RestClient client) {
    this.properties = properties;
    this.client = client;
  }

  private static RestClient defaultClient() {
    var factory =
        new JdkClientHttpRequestFactory(
            HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build());
    factory.setReadTimeout(Duration.ofSeconds(15));
    return RestClient.builder()
        .baseUrl("https://api.tosspayments.com")
        .requestFactory(factory)
        .build();
  }

  public JsonNode lookup(String paymentKey) {
    try {
      return read(
          client
              .get()
              .uri("/v1/payments/{key}", paymentKey)
              .header("Authorization", authorization())
              .retrieve()
              .body(String.class));
    } catch (RestClientException exception) {
      throw unavailable();
    }
  }

  public JsonNode confirm(String paymentKey, String orderId, int amount) {
    try {
      return read(
          client
              .post()
              .uri("/v1/payments/confirm")
              .header("Authorization", authorization())
              .header("Idempotency-Key", "confirm-" + orderId)
              .body(Map.of("paymentKey", paymentKey, "orderId", orderId, "amount", amount))
              .retrieve()
              .body(String.class));
    } catch (RestClientResponseException exception) {
      if (exception.getStatusCode().is4xxClientError()) {
        throw new ResponseStatusException(
            HttpStatus.CONFLICT,
            "Toss approval was rejected. Check the payment status before retrying.");
      }
      throw unavailable();
    } catch (RestClientException exception) {
      throw unavailable();
    }
  }

  public JsonNode cancel(String paymentKey, String orderId, String reason) {
    try {
      return read(
          client
              .post()
              .uri("/v1/payments/{key}/cancel", paymentKey)
              .header("Authorization", authorization())
              .header("Idempotency-Key", "cancel-" + orderId)
              .body(Map.of("cancelReason", reason))
              .retrieve()
              .body(String.class));
    } catch (RestClientException exception) {
      throw unavailable();
    }
  }

  private JsonNode read(String body) {
    try {
      return new ObjectMapper().readTree(body);
    } catch (Exception exception) {
      throw unavailable();
    }
  }

  private String authorization() {
    properties.requireTestKeys();
    return "Basic "
        + Base64.getEncoder()
            .encodeToString((properties.getSecretKey() + ":").getBytes(StandardCharsets.UTF_8));
  }

  private ResponseStatusException unavailable() {
    return new ResponseStatusException(
        HttpStatus.BAD_GATEWAY,
        "Toss could not be reached. Payment status will be checked on retry.");
  }
}

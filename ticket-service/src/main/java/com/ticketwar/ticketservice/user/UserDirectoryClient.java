package com.ticketwar.ticketservice.user;

import java.net.http.HttpClient;
import java.time.Duration;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

@Component
public class UserDirectoryClient {

  private final UserDirectoryClientProperties properties;
  private final RestClient restClient;

  @Autowired
  public UserDirectoryClient(
      UserDirectoryClientProperties properties, RestClient.Builder restClientBuilder) {
    this(properties, buildRestClient(properties, restClientBuilder));
  }

  UserDirectoryClient(UserDirectoryClientProperties properties, RestClient restClient) {
    this.properties = properties;
    this.restClient = restClient;
  }

  public Long resolveActiveUserId(String email) {
    UserDirectoryResponse response =
        restClient
            .post()
            .uri("/internal/user-directory/resolve-by-email")
            .headers(this::addHeaders)
            .body(new UserDirectoryRequest(email))
            .retrieve()
            .body(UserDirectoryResponse.class);
    if (response == null || response.userId() == null) {
      throw new IllegalStateException("User directory returned an empty response.");
    }
    return response.userId();
  }

  private void addHeaders(HttpHeaders headers) {
    if (!properties.getToken().isBlank()) {
      headers.set(properties.getTokenHeader(), properties.getToken());
    }
    String traceId = MDC.get("traceId");
    if (traceId != null && !traceId.isBlank()) {
      headers.set("X-Trace-Id", traceId);
    }
  }

  private record UserDirectoryRequest(String email) {}

  private record UserDirectoryResponse(Long userId) {}

  private static RestClient buildRestClient(
      UserDirectoryClientProperties properties, RestClient.Builder restClientBuilder) {
    Duration timeout = properties.getTimeout();
    HttpClient httpClient = HttpClient.newBuilder().connectTimeout(timeout).build();
    JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(httpClient);
    requestFactory.setReadTimeout(timeout);
    return restClientBuilder
        .baseUrl(properties.getBaseUrl())
        .requestFactory(requestFactory)
        .build();
  }
}

package com.ticketwar.ticketservice.user;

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

class UserDirectoryClientTest {

  @Test
  void resolveActiveUserId_shouldUseScopedInternalToken() {
    UserDirectoryClientProperties properties = new UserDirectoryClientProperties();
    properties.setBaseUrl("http://backend:8080");
    properties.setToken("directory-token");
    RestClient.Builder builder = RestClient.builder().baseUrl(properties.getBaseUrl());
    MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
    UserDirectoryClient client = new UserDirectoryClient(properties, builder.build());

    server
        .expect(once(), requestTo("http://backend:8080/internal/user-directory/resolve-by-email"))
        .andExpect(method(HttpMethod.POST))
        .andExpect(header("X-Internal-Service-Token", "directory-token"))
        .andRespond(withSuccess("{\"userId\":42}", MediaType.APPLICATION_JSON));

    assertThat(client.resolveActiveUserId("friend@example.com")).isEqualTo(42L);
    server.verify();
  }
}

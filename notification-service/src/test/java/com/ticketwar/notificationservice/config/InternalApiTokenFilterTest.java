package com.ticketwar.notificationservice.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

@ExtendWith(MockitoExtension.class)
class InternalApiTokenFilterTest {

  @Mock private FilterChain filterChain;

  private InternalApiTokenProperties properties;
  private InternalApiTokenFilter filter;

  @BeforeEach
  void setUp() {
    properties = new InternalApiTokenProperties();
    filter = new InternalApiTokenFilter(properties);
  }

  @Test
  void internalRequest_shouldFailClosedWhenTokenIsNotConfigured() throws Exception {
    MockHttpServletResponse response = filter("/internal/kafka/failed-events", null);

    assertThat(response.getStatus()).isEqualTo(503);
    verify(filterChain, never())
        .doFilter(org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.any());
  }

  @Test
  void internalRequest_shouldRejectInvalidToken() throws Exception {
    properties.setToken("expected-token");

    MockHttpServletResponse response = filter("/internal/kafka/failed-events", "wrong-token");

    assertThat(response.getStatus()).isEqualTo(401);
  }

  @Test
  void internalRequest_shouldPassWithConfiguredToken() throws Exception {
    properties.setToken("expected-token");
    MockHttpServletRequest request = request("/internal/kafka/failed-events", "expected-token");
    MockHttpServletResponse response = new MockHttpServletResponse();

    filter.doFilter(request, response, filterChain);

    verify(filterChain).doFilter(request, response);
  }

  @Test
  void internalRequest_shouldAcceptPreviousTokenDuringRotation() throws Exception {
    properties.setToken("new-token");
    properties.setPreviousToken("previous-token");
    MockHttpServletRequest request = request("/internal/kafka/failed-events", "previous-token");
    MockHttpServletResponse response = new MockHttpServletResponse();

    filter.doFilter(request, response, filterChain);

    verify(filterChain).doFilter(request, response);
  }

  @Test
  void publicRequest_shouldPassWithoutToken() throws Exception {
    MockHttpServletRequest request = request("/api/v1/health", null);
    MockHttpServletResponse response = new MockHttpServletResponse();

    filter.doFilter(request, response, filterChain);

    verify(filterChain).doFilter(request, response);
  }

  private MockHttpServletResponse filter(String path, String token) throws Exception {
    MockHttpServletRequest request = request(path, token);
    MockHttpServletResponse response = new MockHttpServletResponse();
    filter.doFilter(request, response, filterChain);
    return response;
  }

  private MockHttpServletRequest request(String path, String token) {
    MockHttpServletRequest request = new MockHttpServletRequest("GET", path);
    if (token != null) {
      request.addHeader("X-Internal-Service-Token", token);
    }
    return request;
  }
}

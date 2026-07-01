package com.ticketwar.backend.global.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.ticketwar.backend.global.config.CorsProperties;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

class CsrfOriginGuardFilterTest {

  private CsrfOriginGuardFilter filter;

  @BeforeEach
  void setUp() {
    CorsProperties corsProperties = new CorsProperties();
    corsProperties.setAllowedOrigins(
        List.of("http://localhost:5173", "https://ticket.example.com"));
    filter = new CsrfOriginGuardFilter(corsProperties);
  }

  @Test
  void doFilter_shouldAllowConfiguredOriginForRefresh() throws Exception {
    MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/v1/auth/refresh");
    request.addHeader(HttpHeaders.ORIGIN, "http://localhost:5173");
    MockHttpServletResponse response = new MockHttpServletResponse();

    filter.doFilter(request, response, new MockFilterChain());

    assertEquals(200, response.getStatus());
  }

  @Test
  void doFilter_shouldAllowConfiguredRefererForLogout() throws Exception {
    MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/v1/auth/logout");
    request.addHeader(HttpHeaders.REFERER, "https://ticket.example.com/account");
    MockHttpServletResponse response = new MockHttpServletResponse();

    filter.doFilter(request, response, new MockFilterChain());

    assertEquals(200, response.getStatus());
  }

  @Test
  void doFilter_shouldBlockUnexpectedOriginForCookieAuthEndpoint() throws Exception {
    MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/v1/auth/refresh");
    request.addHeader(HttpHeaders.ORIGIN, "https://evil.example.com");
    MockHttpServletResponse response = new MockHttpServletResponse();

    filter.doFilter(request, response, new MockFilterChain());

    assertEquals(403, response.getStatus());
    assertTrue(response.getContentAsString().contains("COMMON_FORBIDDEN"));
  }

  @Test
  void doFilter_shouldBlockMissingOriginForCookieAuthEndpoint() throws Exception {
    MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/v1/auth/logout");
    MockHttpServletResponse response = new MockHttpServletResponse();

    filter.doFilter(request, response, new MockFilterChain());

    assertEquals(403, response.getStatus());
    assertTrue(response.getContentAsString().contains("COMMON_FORBIDDEN"));
  }

  @Test
  void doFilter_shouldIgnoreNonCookieAuthEndpoint() throws Exception {
    MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/v1/payments");
    request.addHeader(HttpHeaders.ORIGIN, "https://evil.example.com");
    MockHttpServletResponse response = new MockHttpServletResponse();

    filter.doFilter(request, response, new MockFilterChain());

    assertEquals(200, response.getStatus());
  }
}

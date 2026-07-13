package com.ticketwar.paymentservice.config;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

class GatewayIdentityFilterTest {

  @Test
  void filter_shouldRequireTrustedTokenAndVerifiedIdentity() throws Exception {
    InternalApiTokenProperties properties = new InternalApiTokenProperties();
    properties.setToken("payment-token");
    GatewayIdentityFilter filter = new GatewayIdentityFilter(properties);
    MockHttpServletRequest request =
        new MockHttpServletRequest("GET", "/api/v1/payments/pay-1/receipt");
    request.addHeader(GatewayIdentityFilter.GATEWAY_TOKEN_HEADER, "payment-token");
    request.addHeader(GatewayIdentityFilter.USER_ID_HEADER, "51");
    request.addHeader(GatewayIdentityFilter.USER_ROLE_HEADER, "USER");
    MockHttpServletResponse response = new MockHttpServletResponse();
    MockFilterChain chain = new MockFilterChain();

    filter.doFilter(request, response, chain);

    assertThat(response.getStatus()).isEqualTo(200);
    assertThat(chain.getRequest()).isNotNull();
    assertThat(request.getAttribute(GatewayIdentityFilter.USER_ID_ATTRIBUTE)).isEqualTo(51L);
  }

  @Test
  void filter_shouldRejectSpoofedIdentityWithoutGatewayToken() throws Exception {
    InternalApiTokenProperties properties = new InternalApiTokenProperties();
    properties.setToken("payment-token");
    GatewayIdentityFilter filter = new GatewayIdentityFilter(properties);
    MockHttpServletRequest request =
        new MockHttpServletRequest("GET", "/api/v1/payments/pay-1/receipt");
    request.addHeader(GatewayIdentityFilter.USER_ID_HEADER, "51");
    request.addHeader(GatewayIdentityFilter.USER_ROLE_HEADER, "USER");
    MockHttpServletResponse response = new MockHttpServletResponse();

    filter.doFilter(request, response, new MockFilterChain());

    assertThat(response.getStatus()).isEqualTo(401);
  }

  @Test
  void filter_shouldProtectSagaOperationsWithGatewayIdentity() throws Exception {
    InternalApiTokenProperties properties = new InternalApiTokenProperties();
    properties.setToken("payment-token");
    GatewayIdentityFilter filter = new GatewayIdentityFilter(properties);
    MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/v1/admin/msa/sagas");
    request.addHeader(GatewayIdentityFilter.GATEWAY_TOKEN_HEADER, "payment-token");
    request.addHeader(GatewayIdentityFilter.USER_ID_HEADER, "7");
    request.addHeader(GatewayIdentityFilter.USER_ROLE_HEADER, "OPS_ADMIN");
    MockHttpServletResponse response = new MockHttpServletResponse();
    MockFilterChain chain = new MockFilterChain();

    filter.doFilter(request, response, chain);

    assertThat(chain.getRequest()).isNotNull();
    assertThat(request.getAttribute(GatewayIdentityFilter.USER_ROLE_ATTRIBUTE))
        .isEqualTo("OPS_ADMIN");
  }
}

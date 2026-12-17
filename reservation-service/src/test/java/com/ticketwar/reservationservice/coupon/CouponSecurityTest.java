package com.ticketwar.reservationservice.coupon;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.ticketwar.reservationservice.config.GatewayIdentityFilter;
import com.ticketwar.reservationservice.config.InternalApiTokenProperties;
import com.ticketwar.reservationservice.reservation.repository.ReservationCommandStore;
import java.time.Clock;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

class CouponSecurityTest {
  @Test
  void invalidCouponResponseIncludesActionableMessage() throws Exception {
    var service = mock(CouponService.class);
    doThrow(
            new CouponRegistrationException(
                org.springframework.http.HttpStatus.NOT_FOUND,
                "COUPON_INVALID_CODE",
                "Coupon not found.",
                "올바르지 않은 쿠폰 번호입니다. 번호를 다시 확인해 주세요."))
        .when(service)
        .register(1L, "INVALID");
    var mvc =
        org.springframework.test.web.servlet.setup.MockMvcBuilders.standaloneSetup(
                new CouponController(
                    service, mock(ReservationCommandStore.class), Clock.systemUTC()))
            .build();
    mvc.perform(
            org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post(
                    "/api/v1/coupons/register")
                .requestAttr(GatewayIdentityFilter.USER_ID_ATTRIBUTE, 1L)
                .contentType(org.springframework.http.MediaType.APPLICATION_JSON)
                .content("{\"code\":\"INVALID\"}"))
        .andExpect(
            org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isNotFound())
        .andExpect(
            org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath("$.code")
                .value("COUPON_INVALID_CODE"))
        .andExpect(
            org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath("$.detail")
                .value("올바르지 않은 쿠폰 번호입니다. 번호를 다시 확인해 주세요."));
  }

  @Test
  void walletAndAdminEndpointsRejectUntrustedIdentityHeaders() throws Exception {
    var properties = mock(InternalApiTokenProperties.class);
    when(properties.getToken()).thenReturn("local-test-token");
    var filter = new GatewayIdentityFilter(properties);
    for (String path :
        new String[] {"/api/v1/coupons", "/api/v1/coupons/register", "/api/v1/admin/coupons"}) {
      var request = new MockHttpServletRequest("GET", path);
      request.addHeader("X-Authenticated-User-Id", "1");
      var response = new MockHttpServletResponse();
      filter.doFilter(
          request,
          response,
          (req, res) -> {
            throw new AssertionError("Untrusted request reached controller");
          });
      assertThat(response.getStatus()).isEqualTo(401);
    }
  }

  @Test
  void ordinaryUserCannotAdministerCampaigns() {
    var service = mock(CouponService.class);
    var controller =
        new CouponController(service, mock(ReservationCommandStore.class), Clock.systemUTC());
    assertThatThrownBy(() -> controller.campaigns("USER"))
        .isInstanceOf(org.springframework.web.server.ResponseStatusException.class)
        .hasMessageContaining("403");
    verifyNoInteractions(service);
  }
}

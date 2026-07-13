package com.ticketwar.backend.payment.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ticketwar.backend.payment.internal.PaymentEntryReservationCompatibilityController.ReservationPrepareRequest;
import com.ticketwar.backend.payment.internal.PaymentEntryReservationCompatibilityController.ReservationPrepareResponse;
import jakarta.servlet.http.HttpServletRequest;
import java.time.OffsetDateTime;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.server.ResponseStatusException;

@ExtendWith(MockitoExtension.class)
class PaymentEntryReservationCompatibilityControllerTest {

  @Mock private PaymentEntryReservationCompatibilityService service;
  @Mock private HttpServletRequest servletRequest;

  private PaymentEntryReservationCompatibilityProperties properties;
  private PaymentEntryReservationCompatibilityController controller;

  @BeforeEach
  void setUp() {
    properties = new PaymentEntryReservationCompatibilityProperties();
    properties.setToken("payment-token");
    controller = new PaymentEntryReservationCompatibilityController(properties, service);
  }

  @Test
  void prepare_shouldRequireConfiguredInternalToken() {
    when(servletRequest.getHeader("X-Internal-Service-Token")).thenReturn("wrong-token");

    assertThatThrownBy(() -> controller.prepare(servletRequest, request()))
        .isInstanceOf(ResponseStatusException.class)
        .hasMessageContaining("Internal token is required");
  }

  @Test
  void prepare_shouldDelegateWhenPreviousRotationTokenMatches() {
    properties.setPreviousToken("previous-token");
    when(servletRequest.getHeader("X-Internal-Service-Token")).thenReturn("previous-token");
    ReservationPrepareResponse prepared = response();
    when(service.prepare(request())).thenReturn(prepared);

    var result = controller.prepare(servletRequest, request());

    assertThat(result.getBody()).isEqualTo(prepared);
    verify(service).prepare(request());
  }

  private ReservationPrepareRequest request() {
    return new ReservationPrepareRequest(50L, 30L, 40L, 12000, "ADULT", null, "MOBILE_QR");
  }

  private ReservationPrepareResponse response() {
    return new ReservationPrepareResponse(
        20L,
        50L,
        30L,
        40L,
        12000,
        "PAYMENT_PENDING",
        "HELD",
        OffsetDateTime.parse("2026-07-13T00:08:00Z"),
        "ONLINE",
        "GENERAL",
        "ADULT",
        "MOBILE_QR",
        OffsetDateTime.parse("2026-07-14T00:00:00Z"),
        false);
  }
}

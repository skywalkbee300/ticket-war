package com.ticketwar.paymentservice.saga;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ticketwar.paymentservice.config.GatewayIdentityFilter;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockHttpServletRequest;

@ExtendWith(MockitoExtension.class)
class PublicPaymentSagaControllerTest {

  @Mock private PaymentSagaStore sagaStore;
  @Mock private PaymentSagaCoordinator coordinator;

  private PublicPaymentSagaController controller;

  @BeforeEach
  void setUp() {
    controller =
        new PublicPaymentSagaController(
            sagaStore,
            coordinator,
            Clock.fixed(Instant.parse("2026-07-13T00:00:00Z"), ZoneOffset.UTC));
  }

  @Test
  void list_shouldAllowAuditorAndClampLimit() {
    MockHttpServletRequest request = request("AUDITOR");
    when(sagaStore.findRecent(PaymentSagaStatus.MANUAL_REQUIRED, 200)).thenReturn(List.of());

    var response = controller.list(request, PaymentSagaStatus.MANUAL_REQUIRED, 999);

    assertThat(response.getBody()).isNotNull();
    assertThat(response.getBody().items()).isEmpty();
  }

  @Test
  void compensate_shouldRejectAuditorWriteAccess() {
    MockHttpServletRequest request = request("AUDITOR");

    assertThatThrownBy(
            () ->
                controller.compensate(
                    request, "pay-1", new PaymentSagaActionRequest("manual refund")))
        .hasMessageContaining("Insufficient Saga permission");
  }

  @Test
  void compensate_shouldPassReasonAndTraceToCoordinator() {
    MockHttpServletRequest request = request("PAYMENT_ADMIN");
    request.addHeader("X-Trace-Id", "trace-1");

    controller.compensate(request, "pay-1", new PaymentSagaActionRequest(" payment recovery "));

    verify(coordinator).compensateManually("pay-1", "payment recovery", "trace-1");
  }

  private MockHttpServletRequest request(String role) {
    MockHttpServletRequest request = new MockHttpServletRequest();
    request.setAttribute(GatewayIdentityFilter.USER_ROLE_ATTRIBUTE, role);
    return request;
  }
}

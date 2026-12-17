package com.ticketwar.backend.global.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ticketwar.backend.global.exception.BusinessException;
import com.ticketwar.backend.traffic.exception.TrafficErrorCode;
import com.ticketwar.backend.traffic.service.QueueTokenPayload;
import com.ticketwar.backend.traffic.service.QueueTokenService;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

@ExtendWith(MockitoExtension.class)
class GatewayReservationAccessControllerTest {

  @Mock private QueueTokenService queueTokenService;

  @Test
  void authorize_shouldReturnVerifiedUserRoleAndGameHeaders() {
    GatewayReservationAccessController controller =
        new GatewayReservationAccessController(
            queueTokenService,
            org.mockito.Mockito.mock(
                com.ticketwar.backend.reservation.service.BookingAdmissionService.class));
    var authentication =
        new UsernamePasswordAuthenticationToken(
            10L, null, List.of(new SimpleGrantedAuthority("ROLE_USER")));
    when(queueTokenService.verifyActiveSession(10L, "queue-token"))
        .thenReturn(new QueueTokenPayload("jti-1", 10L, 20L, 1000L, "v2"));

    var response = controller.authorize(10L, authentication, "queue-token");

    assertThat(response.getStatusCode().value()).isEqualTo(204);
    assertThat(response.getHeaders().getFirst("X-Authenticated-User-Id")).isEqualTo("10");
    assertThat(response.getHeaders().getFirst("X-Authenticated-User-Role")).isEqualTo("USER");
    assertThat(response.getHeaders().getFirst("X-Authenticated-Game-Id")).isEqualTo("20");
    verify(queueTokenService).verifyActiveSession(10L, "queue-token");
  }

  @Test
  void authorize_shouldRejectMissingQueueToken() {
    GatewayReservationAccessController controller =
        new GatewayReservationAccessController(
            queueTokenService,
            org.mockito.Mockito.mock(
                com.ticketwar.backend.reservation.service.BookingAdmissionService.class));

    assertThat(controller.authorize(10L, null, " ").getStatusCode().value()).isEqualTo(403);
  }

  @Test
  void authorize_shouldReturnForbiddenForRejectedQueueSession() {
    var controller =
        new GatewayReservationAccessController(
            queueTokenService,
            org.mockito.Mockito.mock(
                com.ticketwar.backend.reservation.service.BookingAdmissionService.class));
    when(queueTokenService.verifyActiveSession(10L, "expired-token"))
        .thenThrow(new BusinessException(TrafficErrorCode.QUEUE_REQUIRED));
    assertThat(controller.authorize(10L, null, "expired-token").getStatusCode().value())
        .isEqualTo(403);
  }

  @Test
  void authorize_shouldReturnUnauthorizedWithoutUser() {
    var controller =
        new GatewayReservationAccessController(
            queueTokenService,
            org.mockito.Mockito.mock(
                com.ticketwar.backend.reservation.service.BookingAdmissionService.class));
    assertThat(controller.authorize(null, null, "queue-token").getStatusCode().value())
        .isEqualTo(401);
  }
}

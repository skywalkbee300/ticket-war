package com.ticketwar.reservationservice.reservation.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;

import com.ticketwar.reservationservice.reservation.service.ReservationOperationService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class PublicReservationControllerTest {

  @Mock private ReservationOperationService reservationOperationService;

  @Test
  void releaseHold_shouldDelegateVerifiedGatewayUser() {
    PublicReservationController controller =
        new PublicReservationController(reservationOperationService);

    var response = controller.releaseHold(10L, 20L, "trace-1");

    assertThat(response.getStatusCode().value()).isEqualTo(204);
    verify(reservationOperationService).releaseHoldForUser(10L, 20L, "trace-1");
  }
}

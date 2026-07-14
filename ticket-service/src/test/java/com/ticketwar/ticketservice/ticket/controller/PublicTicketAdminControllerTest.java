package com.ticketwar.ticketservice.ticket.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;

import com.ticketwar.ticketservice.ticket.dto.PublicTicketVerifyRequestDto;
import com.ticketwar.ticketservice.ticket.service.TicketOperationService;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

class PublicTicketAdminControllerTest {

  @Test
  void verifyAndCheckIn_shouldRejectNonGateRole() {
    TicketOperationService ticketOperationService = mock(TicketOperationService.class);
    PublicTicketAdminController controller =
        new PublicTicketAdminController(ticketOperationService);

    assertThatThrownBy(
            () ->
                controller.verifyAndCheckIn(
                    99L, "USER", new PublicTicketVerifyRequestDto("signed-ticket-qr", "GATE-A")))
        .isInstanceOf(ResponseStatusException.class)
        .satisfies(
            throwable ->
                assertThat(((ResponseStatusException) throwable).getStatusCode().value())
                    .isEqualTo(403));
    verifyNoInteractions(ticketOperationService);
  }
}

package com.ticketwar.ticketservice.ticket.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.ticketwar.ticketservice.ticket.dto.TicketQrCheckInRequestDto;
import com.ticketwar.ticketservice.ticket.dto.TicketQrCheckInResponseDto;
import com.ticketwar.ticketservice.ticket.service.PublicTicketQueryService;
import com.ticketwar.ticketservice.ticket.service.TicketOperationService;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

class InternalTicketControllerTest {

  @Test
  void verifyAndCheckIn_shouldReturnStableErrorCodeForCancelledTicket() {
    TicketOperationService ticketOperationService = mock(TicketOperationService.class);
    InternalTicketController controller =
        new InternalTicketController(ticketOperationService, mock(PublicTicketQueryService.class));
    when(ticketOperationService.verifyAndCheckIn("qr-token", 99L, "GATE-A", "trace-1"))
        .thenThrow(
            new ResponseStatusException(HttpStatus.CONFLICT, "Cancelled ticket cannot be used."));

    TicketQrCheckInResponseDto response =
        controller.verifyAndCheckIn(
            new TicketQrCheckInRequestDto("qr-token", 99L, "GATE-A"), "trace-1");

    assertThat(response.verified()).isFalse();
    assertThat(response.errorCode()).isEqualTo("TICKET_CANCELLED");
  }
}

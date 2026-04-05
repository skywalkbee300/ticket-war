package com.ticketwar.backend.ticket.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ticketwar.backend.ticket.dto.TicketListResponseDto;
import com.ticketwar.backend.ticket.dto.TicketResponseDto;
import com.ticketwar.backend.ticket.service.TicketService;
import java.time.OffsetDateTime;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.ResponseEntity;

@ExtendWith(MockitoExtension.class)
class TicketControllerTest {

  @Mock private TicketService ticketService;

  private TicketController controller;

  @BeforeEach
  void setUp() {
    controller = new TicketController(ticketService);
  }

  @Test
  void getMyTickets_shouldDelegateToService() {
    Long userId = 10L;
    TicketListResponseDto serviceResponse =
        new TicketListResponseDto(
            List.of(
                new TicketResponseDto(
                    "tk_1",
                    "pay_1",
                    1L,
                    "잠실야구장",
                    "두산",
                    "LG",
                    OffsetDateTime.parse("2026-05-10T18:30:00+09:00"),
                    101L,
                    "R",
                    "A",
                    12,
                    "ISSUED",
                    OffsetDateTime.parse("2026-05-10T18:20:00+09:00"),
                    null,
                    "qr-token")));
    when(ticketService.getMyTickets(userId)).thenReturn(serviceResponse);

    ResponseEntity<TicketListResponseDto> response = controller.getMyTickets(userId);

    assertEquals(200, response.getStatusCode().value());
    assertEquals(1, response.getBody().tickets().size());
    verify(ticketService).getMyTickets(userId);
  }

  @Test
  void getMyTicket_shouldDelegateToService() {
    Long userId = 10L;
    String ticketNumber = "tk_1";
    TicketResponseDto serviceResponse =
        new TicketResponseDto(
            ticketNumber,
            "pay_1",
            1L,
            "잠실야구장",
            "두산",
            "LG",
            OffsetDateTime.parse("2026-05-10T18:30:00+09:00"),
            101L,
            "R",
            "A",
            12,
            "ISSUED",
            OffsetDateTime.parse("2026-05-10T18:20:00+09:00"),
            null,
            "qr-token");
    when(ticketService.getMyTicket(userId, ticketNumber)).thenReturn(serviceResponse);

    ResponseEntity<TicketResponseDto> response = controller.getMyTicket(userId, ticketNumber);

    assertEquals(200, response.getStatusCode().value());
    assertEquals(ticketNumber, response.getBody().ticketNumber());
    verify(ticketService).getMyTicket(userId, ticketNumber);
  }
}

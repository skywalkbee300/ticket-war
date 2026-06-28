package com.ticketwar.backend.ticket.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ticketwar.backend.ticket.dto.TicketGiftRequestDto;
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
        new TicketListResponseDto(List.of(ticketResponse("tk_1")));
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
    TicketResponseDto serviceResponse = ticketResponse(ticketNumber);
    when(ticketService.getMyTicket(userId, ticketNumber)).thenReturn(serviceResponse);

    ResponseEntity<TicketResponseDto> response = controller.getMyTicket(userId, ticketNumber);

    assertEquals(200, response.getStatusCode().value());
    assertEquals(ticketNumber, response.getBody().ticketNumber());
    verify(ticketService).getMyTicket(userId, ticketNumber);
  }

  @Test
  void giftTicket_shouldDelegateToService() {
    Long userId = 10L;
    String ticketNumber = "tk_1";
    TicketGiftRequestDto request = new TicketGiftRequestDto("friend@example.com", "즐겁게 보고 와!");
    TicketResponseDto serviceResponse = ticketResponse(ticketNumber);
    when(ticketService.giftTicket(userId, ticketNumber, request)).thenReturn(serviceResponse);

    ResponseEntity<TicketResponseDto> response =
        controller.giftTicket(userId, ticketNumber, request);

    assertEquals(200, response.getStatusCode().value());
    assertEquals(ticketNumber, response.getBody().ticketNumber());
    verify(ticketService).giftTicket(userId, ticketNumber, request);
  }

  @Test
  void acceptGift_shouldDelegateToService() {
    Long userId = 20L;
    String ticketNumber = "tk_1";
    TicketResponseDto serviceResponse = ticketResponse(ticketNumber);
    when(ticketService.acceptGift(userId, ticketNumber)).thenReturn(serviceResponse);

    ResponseEntity<TicketResponseDto> response = controller.acceptGift(userId, ticketNumber);

    assertEquals(200, response.getStatusCode().value());
    assertEquals(ticketNumber, response.getBody().ticketNumber());
    verify(ticketService).acceptGift(userId, ticketNumber);
  }

  @Test
  void declineGift_shouldDelegateToService() {
    Long userId = 20L;
    String ticketNumber = "tk_1";
    TicketResponseDto serviceResponse = ticketResponse(ticketNumber);
    when(ticketService.declineGift(userId, ticketNumber)).thenReturn(serviceResponse);

    ResponseEntity<TicketResponseDto> response = controller.declineGift(userId, ticketNumber);

    assertEquals(200, response.getStatusCode().value());
    assertEquals(ticketNumber, response.getBody().ticketNumber());
    verify(ticketService).declineGift(userId, ticketNumber);
  }

  @Test
  void revokeGift_shouldDelegateToService() {
    Long userId = 10L;
    String ticketNumber = "tk_1";
    TicketResponseDto serviceResponse = ticketResponse(ticketNumber);
    when(ticketService.revokeGift(userId, ticketNumber)).thenReturn(serviceResponse);

    ResponseEntity<TicketResponseDto> response = controller.revokeGift(userId, ticketNumber);

    assertEquals(200, response.getStatusCode().value());
    assertEquals(ticketNumber, response.getBody().ticketNumber());
    verify(ticketService).revokeGift(userId, ticketNumber);
  }

  private TicketResponseDto ticketResponse(String ticketNumber) {
    return new TicketResponseDto(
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
  }
}

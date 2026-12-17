package com.ticketwar.backend.ticket.controller;

import com.ticketwar.backend.ticket.docs.TicketApiDocs;
import com.ticketwar.backend.ticket.dto.TicketGiftRequestDto;
import com.ticketwar.backend.ticket.dto.TicketListResponseDto;
import com.ticketwar.backend.ticket.dto.TicketResponseDto;
import com.ticketwar.backend.ticket.service.TicketService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/tickets")
public class TicketController implements TicketApiDocs {

  private final TicketService ticketService;

  public TicketController(TicketService ticketService) {
    this.ticketService = ticketService;
  }

  @GetMapping
  @Override
  public ResponseEntity<TicketListResponseDto> getMyTickets(@AuthenticationPrincipal Long userId) {
    return ResponseEntity.ok(ticketService.getMyTickets(userId));
  }

  @GetMapping("/{ticketNumber}")
  @Override
  public ResponseEntity<TicketResponseDto> getMyTicket(
      @AuthenticationPrincipal Long userId, @PathVariable String ticketNumber) {
    return ResponseEntity.ok(ticketService.getMyTicket(userId, ticketNumber));
  }

  @PostMapping("/{ticketNumber}/gift")
  @Override
  public ResponseEntity<TicketResponseDto> giftTicket(
      @AuthenticationPrincipal Long userId,
      @PathVariable String ticketNumber,
      @Valid @RequestBody TicketGiftRequestDto request) {
    return ResponseEntity.ok(ticketService.giftTicket(userId, ticketNumber, request));
  }

  @PostMapping("/{ticketNumber}/gift/accept")
  @Override
  public ResponseEntity<TicketResponseDto> acceptGift(
      @AuthenticationPrincipal Long userId, @PathVariable String ticketNumber) {
    return ResponseEntity.ok(ticketService.acceptGift(userId, ticketNumber));
  }

  @PostMapping("/{ticketNumber}/gift/decline")
  @Override
  public ResponseEntity<TicketResponseDto> declineGift(
      @AuthenticationPrincipal Long userId, @PathVariable String ticketNumber) {
    return ResponseEntity.ok(ticketService.declineGift(userId, ticketNumber));
  }

  @PostMapping("/{ticketNumber}/gift/revoke")
  @Override
  public ResponseEntity<TicketResponseDto> revokeGift(
      @AuthenticationPrincipal Long userId, @PathVariable String ticketNumber) {
    return ResponseEntity.ok(ticketService.revokeGift(userId, ticketNumber));
  }

  @PostMapping("/{ticketNumber}/gift/return")
  public ResponseEntity<Void> returnGift(
      @AuthenticationPrincipal Long userId, @PathVariable String ticketNumber) {
    ticketService.returnGift(userId, ticketNumber);
    return ResponseEntity.noContent().build();
  }
}

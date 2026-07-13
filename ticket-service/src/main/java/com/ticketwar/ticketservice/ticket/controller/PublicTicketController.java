package com.ticketwar.ticketservice.ticket.controller;

import com.ticketwar.ticketservice.config.GatewayIdentityFilter;
import com.ticketwar.ticketservice.ticket.dto.PublicTicketListResponseDto;
import com.ticketwar.ticketservice.ticket.dto.PublicTicketResponseDto;
import com.ticketwar.ticketservice.ticket.service.PublicTicketQueryService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/tickets")
public class PublicTicketController {

  private final PublicTicketQueryService publicTicketQueryService;

  public PublicTicketController(PublicTicketQueryService publicTicketQueryService) {
    this.publicTicketQueryService = publicTicketQueryService;
  }

  @GetMapping
  public ResponseEntity<PublicTicketListResponseDto> getMyTickets(
      @RequestAttribute(GatewayIdentityFilter.USER_ID_ATTRIBUTE) Long userId) {
    return ResponseEntity.ok(publicTicketQueryService.getMyTickets(userId));
  }

  @GetMapping("/{ticketNumber}")
  public ResponseEntity<PublicTicketResponseDto> getMyTicket(
      @RequestAttribute(GatewayIdentityFilter.USER_ID_ATTRIBUTE) Long userId,
      @PathVariable String ticketNumber) {
    return ResponseEntity.ok(publicTicketQueryService.getMyTicket(userId, ticketNumber));
  }
}

package com.ticketwar.ticketservice.ticket.controller;

import com.ticketwar.ticketservice.config.GatewayIdentityFilter;
import com.ticketwar.ticketservice.ticket.dto.PublicTicketGiftRequestDto;
import com.ticketwar.ticketservice.ticket.dto.PublicTicketListResponseDto;
import com.ticketwar.ticketservice.ticket.dto.PublicTicketResponseDto;
import com.ticketwar.ticketservice.ticket.service.PublicTicketGiftService;
import com.ticketwar.ticketservice.ticket.service.PublicTicketQueryService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/tickets")
public class PublicTicketController {

  private final PublicTicketQueryService publicTicketQueryService;
  private final PublicTicketGiftService publicTicketGiftService;

  public PublicTicketController(
      PublicTicketQueryService publicTicketQueryService,
      PublicTicketGiftService publicTicketGiftService) {
    this.publicTicketQueryService = publicTicketQueryService;
    this.publicTicketGiftService = publicTicketGiftService;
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

  @PostMapping("/{ticketNumber}/gift")
  public ResponseEntity<PublicTicketResponseDto> giftTicket(
      @RequestAttribute(GatewayIdentityFilter.USER_ID_ATTRIBUTE) Long userId,
      @PathVariable String ticketNumber,
      @Valid @RequestBody PublicTicketGiftRequestDto request) {
    publicTicketGiftService.requestGift(userId, ticketNumber, request);
    return ResponseEntity.ok(
        publicTicketQueryService.getTicketForGiftParticipant(userId, ticketNumber));
  }

  @PostMapping("/{ticketNumber}/gift/accept")
  public ResponseEntity<PublicTicketResponseDto> acceptGift(
      @RequestAttribute(GatewayIdentityFilter.USER_ID_ATTRIBUTE) Long userId,
      @PathVariable String ticketNumber) {
    publicTicketGiftService.acceptGift(userId, ticketNumber);
    return ResponseEntity.ok(
        publicTicketQueryService.getTicketForGiftParticipant(userId, ticketNumber));
  }

  @PostMapping("/{ticketNumber}/gift/decline")
  public ResponseEntity<PublicTicketResponseDto> declineGift(
      @RequestAttribute(GatewayIdentityFilter.USER_ID_ATTRIBUTE) Long userId,
      @PathVariable String ticketNumber) {
    publicTicketGiftService.declineGift(userId, ticketNumber);
    return ResponseEntity.ok(
        publicTicketQueryService.getTicketForGiftParticipant(userId, ticketNumber));
  }

  @PostMapping("/{ticketNumber}/gift/revoke")
  public ResponseEntity<PublicTicketResponseDto> revokeGift(
      @RequestAttribute(GatewayIdentityFilter.USER_ID_ATTRIBUTE) Long userId,
      @PathVariable String ticketNumber) {
    publicTicketGiftService.revokeGift(userId, ticketNumber);
    return ResponseEntity.ok(
        publicTicketQueryService.getTicketForGiftParticipant(userId, ticketNumber));
  }

  @PostMapping("/{ticketNumber}/gift/return")
  public ResponseEntity<Void> returnGift(
      @RequestAttribute(GatewayIdentityFilter.USER_ID_ATTRIBUTE) Long userId,
      @PathVariable String ticketNumber) {
    publicTicketGiftService.returnGift(userId, ticketNumber);
    return ResponseEntity.noContent().build();
  }
}

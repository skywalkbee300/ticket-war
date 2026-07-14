package com.ticketwar.ticketservice.ticket.controller;

import com.ticketwar.ticketservice.config.GatewayIdentityFilter;
import com.ticketwar.ticketservice.ticket.dto.PublicTicketVerifyRequestDto;
import com.ticketwar.ticketservice.ticket.dto.PublicTicketVerifyResponseDto;
import com.ticketwar.ticketservice.ticket.service.TicketOperationService;
import jakarta.validation.Valid;
import java.util.Set;
import org.slf4j.MDC;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/v1/admin/tickets")
public class PublicTicketAdminController {

  private static final Set<String> CHECK_IN_ROLES = Set.of("GATE_ADMIN", "SUPER_ADMIN");

  private final TicketOperationService ticketOperationService;

  public PublicTicketAdminController(TicketOperationService ticketOperationService) {
    this.ticketOperationService = ticketOperationService;
  }

  @PostMapping("/verify")
  public ResponseEntity<PublicTicketVerifyResponseDto> verifyAndCheckIn(
      @RequestAttribute(GatewayIdentityFilter.USER_ID_ATTRIBUTE) Long adminId,
      @RequestAttribute(GatewayIdentityFilter.USER_ROLE_ATTRIBUTE) String role,
      @Valid @RequestBody PublicTicketVerifyRequestDto request) {
    requireCheckInRole(role);
    return ResponseEntity.ok(
        ticketOperationService.verifyAndCheckIn(
            request.qrToken(), adminId, request.gate(), MDC.get("traceId")));
  }

  private void requireCheckInRole(String role) {
    if (role == null || !CHECK_IN_ROLES.contains(role.trim())) {
      throw new ResponseStatusException(
          HttpStatus.FORBIDDEN, "Gate administrator role is required.");
    }
  }
}

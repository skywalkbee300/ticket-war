package com.ticketwar.backend.ticket.controller;

import com.ticketwar.backend.global.security.AdminAuthorizationService;
import com.ticketwar.backend.global.security.Role;
import com.ticketwar.backend.ticket.docs.TicketAdminApiDocs;
import com.ticketwar.backend.ticket.dto.TicketVerifyRequestDto;
import com.ticketwar.backend.ticket.dto.TicketVerifyResponseDto;
import com.ticketwar.backend.ticket.service.TicketService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin/tickets")
public class TicketAdminController implements TicketAdminApiDocs {

  private final TicketService ticketService;
  private final AdminAuthorizationService adminAuthorizationService;

  public TicketAdminController(
      TicketService ticketService, AdminAuthorizationService adminAuthorizationService) {
    this.ticketService = ticketService;
    this.adminAuthorizationService = adminAuthorizationService;
  }

  @PostMapping("/verify")
  @Override
  public ResponseEntity<TicketVerifyResponseDto> verifyAndCheckIn(
      @AuthenticationPrincipal Long adminId,
      Authentication authentication,
      @Valid @RequestBody TicketVerifyRequestDto request) {
    adminAuthorizationService.requireAny(authentication, Role.GATE_ADMIN);
    return ResponseEntity.ok(
        ticketService.verifyAndCheckIn(adminId, request.qrToken(), request.gate()));
  }
}

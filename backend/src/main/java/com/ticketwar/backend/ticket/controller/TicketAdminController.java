package com.ticketwar.backend.ticket.controller;

import com.ticketwar.backend.global.exception.BusinessException;
import com.ticketwar.backend.global.exception.CommonErrorCode;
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

  private static final String ADMIN_AUTHORITY = "ROLE_ADMIN";

  private final TicketService ticketService;

  public TicketAdminController(TicketService ticketService) {
    this.ticketService = ticketService;
  }

  @PostMapping("/verify")
  @Override
  public ResponseEntity<TicketVerifyResponseDto> verifyAndCheckIn(
      @AuthenticationPrincipal Long adminId,
      Authentication authentication,
      @Valid @RequestBody TicketVerifyRequestDto request) {
    ensureAdminAuthority(authentication);
    return ResponseEntity.ok(
        ticketService.verifyAndCheckIn(adminId, request.qrToken(), request.gate()));
  }

  private void ensureAdminAuthority(Authentication authentication) {
    if (authentication == null
        || authentication.getAuthorities() == null
        || authentication.getAuthorities().stream()
            .noneMatch(authority -> ADMIN_AUTHORITY.equals(authority.getAuthority()))) {
      throw new BusinessException(CommonErrorCode.FORBIDDEN);
    }
  }
}

package com.ticketwar.backend.ticket.controller;

import com.ticketwar.backend.global.security.AdminAuthorizationService;
import com.ticketwar.backend.global.security.Role;
import com.ticketwar.backend.ticket.docs.TicketAdminApiDocs;
import com.ticketwar.backend.ticket.dto.AdminTicketCheckInStatsResponseDto;
import com.ticketwar.backend.ticket.dto.TicketVerifyRequestDto;
import com.ticketwar.backend.ticket.dto.TicketVerifyResponseDto;
import com.ticketwar.backend.ticket.service.TicketCheckInEventService;
import com.ticketwar.backend.ticket.service.TicketCheckInRuntimePort;
import jakarta.validation.Valid;
import java.time.OffsetDateTime;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin/tickets")
public class TicketAdminController implements TicketAdminApiDocs {

  private static final Logger log = LoggerFactory.getLogger(TicketAdminController.class);

  private final TicketCheckInRuntimePort ticketCheckInRuntimePort;
  private final TicketCheckInEventService ticketCheckInEventService;
  private final AdminAuthorizationService adminAuthorizationService;

  public TicketAdminController(
      TicketCheckInRuntimePort ticketCheckInRuntimePort,
      TicketCheckInEventService ticketCheckInEventService,
      AdminAuthorizationService adminAuthorizationService) {
    this.ticketCheckInRuntimePort = ticketCheckInRuntimePort;
    this.ticketCheckInEventService = ticketCheckInEventService;
    this.adminAuthorizationService = adminAuthorizationService;
  }

  @PostMapping("/verify")
  @Override
  public ResponseEntity<TicketVerifyResponseDto> verifyAndCheckIn(
      @AuthenticationPrincipal Long adminId,
      Authentication authentication,
      @Valid @RequestBody TicketVerifyRequestDto request) {
    adminAuthorizationService.requireAny(authentication, Role.GATE_ADMIN);
    try {
      TicketVerifyResponseDto response =
          ticketCheckInRuntimePort.verifyAndCheckIn(adminId, request.qrToken(), request.gate());
      recordSuccessSafely(adminId, response);
      return ResponseEntity.ok(response);
    } catch (RuntimeException exception) {
      recordFailureSafely(adminId, request.gate(), exception);
      throw exception;
    }
  }

  @GetMapping("/check-in/stats")
  public ResponseEntity<AdminTicketCheckInStatsResponseDto> getCheckInStats(
      Authentication authentication,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
          OffsetDateTime from,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
          OffsetDateTime to) {
    adminAuthorizationService.requireAny(
        authentication, Role.GATE_ADMIN, Role.OPS_ADMIN, Role.AUDITOR);
    return ResponseEntity.ok(ticketCheckInEventService.getStats(from, to));
  }

  private void recordSuccessSafely(Long adminId, TicketVerifyResponseDto response) {
    try {
      ticketCheckInEventService.recordSuccess(adminId, response);
    } catch (RuntimeException exception) {
      log.warn(
          "Failed to record ticket check-in success event. ticketNumber={}",
          response.ticketNumber(),
          exception);
    }
  }

  private void recordFailureSafely(Long adminId, String gate, RuntimeException checkInException) {
    try {
      ticketCheckInEventService.recordFailure(adminId, gate, checkInException);
    } catch (RuntimeException loggingException) {
      log.warn("Failed to record ticket check-in failure event. gate={}", gate, loggingException);
    }
  }
}

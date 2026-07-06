package com.ticketwar.ticketservice.ticket.controller;

import com.ticketwar.ticketservice.ticket.dto.TicketIssueRequestDto;
import com.ticketwar.ticketservice.ticket.dto.TicketOperationRequestDto;
import com.ticketwar.ticketservice.ticket.dto.TicketOperationResponseDto;
import com.ticketwar.ticketservice.ticket.dto.TicketSnapshotResponseDto;
import com.ticketwar.ticketservice.ticket.service.TicketOperationService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/internal/tickets")
public class InternalTicketController {

  private final TicketOperationService ticketOperationService;

  public InternalTicketController(TicketOperationService ticketOperationService) {
    this.ticketOperationService = ticketOperationService;
  }

  @GetMapping("/{ticketNumber}")
  public TicketSnapshotResponseDto getTicket(@PathVariable String ticketNumber) {
    return ticketOperationService.getTicket(ticketNumber);
  }

  @PostMapping("/issue")
  public TicketOperationResponseDto issue(
      @RequestBody TicketIssueRequestDto request,
      @RequestHeader(value = "X-Trace-Id", required = false) String traceId) {
    return ticketOperationService.issue(request, traceId);
  }

  @PostMapping("/{ticketNumber}/cancel")
  public TicketOperationResponseDto cancel(
      @PathVariable String ticketNumber,
      @RequestBody(required = false) TicketOperationRequestDto request,
      @RequestHeader(value = "X-Trace-Id", required = false) String traceId) {
    return ticketOperationService.cancel(ticketNumber, request, traceId);
  }

  @PostMapping("/by-payment/{paymentRequestId}/cancel")
  public TicketOperationResponseDto cancelByPaymentRequestId(
      @PathVariable String paymentRequestId,
      @RequestBody(required = false) TicketOperationRequestDto request,
      @RequestHeader(value = "X-Trace-Id", required = false) String traceId) {
    return ticketOperationService.cancelByPaymentRequestId(paymentRequestId, request, traceId);
  }

  @PostMapping("/{ticketNumber}/check-in")
  public TicketOperationResponseDto checkIn(
      @PathVariable String ticketNumber,
      @RequestBody(required = false) TicketOperationRequestDto request,
      @RequestHeader(value = "X-Trace-Id", required = false) String traceId) {
    return ticketOperationService.checkIn(ticketNumber, request, traceId);
  }
}

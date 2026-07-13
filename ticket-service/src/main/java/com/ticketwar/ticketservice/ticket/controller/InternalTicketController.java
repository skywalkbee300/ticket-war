package com.ticketwar.ticketservice.ticket.controller;

import com.ticketwar.ticketservice.ticket.dto.PublicTicketListResponseDto;
import com.ticketwar.ticketservice.ticket.dto.TicketIssueRequestDto;
import com.ticketwar.ticketservice.ticket.dto.TicketOperationRequestDto;
import com.ticketwar.ticketservice.ticket.dto.TicketOperationResponseDto;
import com.ticketwar.ticketservice.ticket.dto.TicketProjectionListResponseDto;
import com.ticketwar.ticketservice.ticket.dto.TicketProjectionQueryRequestDto;
import com.ticketwar.ticketservice.ticket.dto.TicketQrCheckInRequestDto;
import com.ticketwar.ticketservice.ticket.dto.TicketQrCheckInResponseDto;
import com.ticketwar.ticketservice.ticket.dto.TicketSnapshotResponseDto;
import com.ticketwar.ticketservice.ticket.service.PublicTicketQueryService;
import com.ticketwar.ticketservice.ticket.service.TicketOperationService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/internal/tickets")
public class InternalTicketController {

  private final TicketOperationService ticketOperationService;
  private final PublicTicketQueryService publicTicketQueryService;

  public InternalTicketController(
      TicketOperationService ticketOperationService,
      PublicTicketQueryService publicTicketQueryService) {
    this.ticketOperationService = ticketOperationService;
    this.publicTicketQueryService = publicTicketQueryService;
  }

  @GetMapping("/{ticketNumber}")
  public TicketSnapshotResponseDto getTicket(@PathVariable String ticketNumber) {
    return ticketOperationService.getTicket(ticketNumber);
  }

  @GetMapping("/by-owner/{userId}")
  public PublicTicketListResponseDto getTicketsByOwner(@PathVariable Long userId) {
    return publicTicketQueryService.getOwnedTickets(userId);
  }

  @PostMapping("/by-reservations")
  public TicketProjectionListResponseDto getTicketsByReservationIds(
      @RequestBody TicketProjectionQueryRequestDto request) {
    return publicTicketQueryService.getTicketProjectionsByReservationIds(
        request == null ? null : request.reservationIds());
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

  @PostMapping("/verify")
  public TicketQrCheckInResponseDto verifyAndCheckIn(
      @RequestBody TicketQrCheckInRequestDto request,
      @RequestHeader(value = "X-Trace-Id", required = false) String traceId) {
    try {
      return TicketQrCheckInResponseDto.success(
          ticketOperationService.verifyAndCheckIn(
              request == null ? null : request.qrToken(),
              request == null ? null : request.actorId(),
              request == null ? null : request.gate(),
              traceId));
    } catch (ResponseStatusException exception) {
      return TicketQrCheckInResponseDto.rejected(toCheckInErrorCode(exception));
    }
  }

  private String toCheckInErrorCode(ResponseStatusException exception) {
    return switch (exception.getStatusCode().value()) {
      case 400 -> "TICKET_QR_INVALID";
      case 401 -> "COMMON_UNAUTHORIZED";
      case 404 -> "TICKET_NOT_FOUND";
      case 409 ->
          exception.getReason() != null && exception.getReason().startsWith("Cancelled ticket")
              ? "TICKET_CANCELLED"
              : "TICKET_ALREADY_CHECKED_IN";
      default -> throw exception;
    };
  }
}

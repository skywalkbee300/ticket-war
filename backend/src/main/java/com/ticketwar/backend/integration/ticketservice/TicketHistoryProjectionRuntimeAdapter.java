package com.ticketwar.backend.integration.ticketservice;

import com.ticketwar.backend.integration.config.MsaRuntimeProperties;
import com.ticketwar.backend.ticket.entity.Ticket;
import com.ticketwar.backend.ticket.repository.TicketRepository;
import com.ticketwar.backend.ticket.service.TicketHistoryProjection;
import com.ticketwar.backend.ticket.service.TicketHistoryProjectionPort;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClientException;
import org.springframework.web.server.ResponseStatusException;

@Component
public class TicketHistoryProjectionRuntimeAdapter implements TicketHistoryProjectionPort {

  private final MsaRuntimeProperties msaRuntimeProperties;
  private final TicketRepository ticketRepository;
  private final ExternalTicketServiceClient externalTicketServiceClient;

  public TicketHistoryProjectionRuntimeAdapter(
      MsaRuntimeProperties msaRuntimeProperties,
      TicketRepository ticketRepository,
      ExternalTicketServiceClient externalTicketServiceClient) {
    this.msaRuntimeProperties = msaRuntimeProperties;
    this.ticketRepository = ticketRepository;
    this.externalTicketServiceClient = externalTicketServiceClient;
  }

  @Override
  public List<TicketHistoryProjection> findByReservationIds(List<Long> reservationIds) {
    if (reservationIds == null || reservationIds.isEmpty()) {
      return List.of();
    }
    if (!msaRuntimeProperties.isTicketEnabled()) {
      return ticketRepository.findHistoryByReservationIds(reservationIds).stream()
          .map(this::toProjection)
          .toList();
    }
    try {
      ExternalTicketHistoryProjectionList response =
          externalTicketServiceClient.getTicketsByReservationIds(reservationIds);
      if (response == null || response.tickets() == null) {
        throw new ResponseStatusException(
            HttpStatus.BAD_GATEWAY, "ticket-service returned an invalid projection response.");
      }
      return response.tickets().stream().map(this::toProjection).toList();
    } catch (RestClientException exception) {
      throw new ResponseStatusException(
          HttpStatus.SERVICE_UNAVAILABLE,
          "ticket-service history projection is unavailable.",
          exception);
    }
  }

  private TicketHistoryProjection toProjection(Ticket ticket) {
    return new TicketHistoryProjection(
        ticket.getReservation().getId(),
        ticket.getTicketNumber(),
        ticket.getStatus().name(),
        ticket.getIssuedAt(),
        ticket.getCheckedInAt(),
        ticket.getCancelledAt());
  }

  private TicketHistoryProjection toProjection(ExternalTicketHistoryProjection ticket) {
    return new TicketHistoryProjection(
        ticket.reservationId(),
        ticket.ticketNumber(),
        ticket.status(),
        ticket.issuedAt(),
        ticket.checkedInAt(),
        ticket.cancelledAt());
  }
}

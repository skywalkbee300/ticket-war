package com.ticketwar.backend.integration.ticketservice;

import com.ticketwar.backend.integration.config.MsaRuntimeProperties;
import com.ticketwar.backend.membership.service.SeasonPassTicketProjection;
import com.ticketwar.backend.membership.service.SeasonPassTicketProjectionPort;
import com.ticketwar.backend.ticket.entity.Ticket;
import com.ticketwar.backend.ticket.repository.TicketRepository;
import java.util.List;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClientException;

@Component
public class SeasonPassTicketProjectionRuntimeAdapter implements SeasonPassTicketProjectionPort {

  private final MsaRuntimeProperties msaRuntimeProperties;
  private final TicketRepository ticketRepository;
  private final ExternalTicketServiceClient externalTicketServiceClient;

  public SeasonPassTicketProjectionRuntimeAdapter(
      MsaRuntimeProperties msaRuntimeProperties,
      TicketRepository ticketRepository,
      ExternalTicketServiceClient externalTicketServiceClient) {
    this.msaRuntimeProperties = msaRuntimeProperties;
    this.ticketRepository = ticketRepository;
    this.externalTicketServiceClient = externalTicketServiceClient;
  }

  @Override
  public List<SeasonPassTicketProjection> findByOwnerUserId(Long userId) {
    if (!msaRuntimeProperties.isTicketEnabled()) {
      return ticketRepository.findSeasonPassTicketsByUserId(userId).stream()
          .map(this::toProjection)
          .toList();
    }
    try {
      ExternalTicketOwnerProjectionList response =
          externalTicketServiceClient.getTicketsByOwner(userId);
      if (response == null || response.tickets() == null) {
        return List.of();
      }
      return response.tickets().stream()
          .filter(ticket -> "SEASON_TICKET".equals(ticket.bookingChannel()))
          .map(this::toProjection)
          .toList();
    } catch (RestClientException exception) {
      throw new org.springframework.web.server.ResponseStatusException(
          org.springframework.http.HttpStatus.SERVICE_UNAVAILABLE,
          "ticket-service season pass projection is unavailable.",
          exception);
    }
  }

  private SeasonPassTicketProjection toProjection(Ticket ticket) {
    var reservation = ticket.getReservation();
    var game = reservation.getGame();
    var seat = reservation.getSeat();
    return new SeasonPassTicketProjection(
        ticket.getTicketNumber(),
        game.getId(),
        game.getHomeTeam(),
        game.getAwayTeam(),
        game.getStadiumName(),
        game.getStartsAt(),
        game.getStatus().name(),
        seat.getId(),
        seat.getSection(),
        seat.getRowLabel(),
        seat.getSeatNumber(),
        ticket.getStatus().name(),
        ticket.supportsMobileQr());
  }

  private SeasonPassTicketProjection toProjection(ExternalTicketOwnerProjection ticket) {
    return new SeasonPassTicketProjection(
        ticket.ticketNumber(),
        ticket.gameId(),
        ticket.homeTeam(),
        ticket.awayTeam(),
        ticket.stadiumName(),
        ticket.startsAt(),
        ticket.gameStatus(),
        ticket.seatId(),
        ticket.section(),
        ticket.rowLabel(),
        ticket.seatNumber(),
        ticket.status(),
        "MOBILE_QR".equals(ticket.deliveryMethod()));
  }
}

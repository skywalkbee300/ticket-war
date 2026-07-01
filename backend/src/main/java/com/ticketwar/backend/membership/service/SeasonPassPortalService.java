package com.ticketwar.backend.membership.service;

import com.ticketwar.backend.global.exception.BusinessException;
import com.ticketwar.backend.global.exception.CommonErrorCode;
import com.ticketwar.backend.membership.dto.SeasonPassPortalResponseDto;
import com.ticketwar.backend.membership.dto.SeasonPassTicketResponseDto;
import com.ticketwar.backend.ticket.entity.Ticket;
import com.ticketwar.backend.ticket.entity.TicketStatus;
import com.ticketwar.backend.ticket.repository.TicketRepository;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class SeasonPassPortalService {

  private final TicketRepository ticketRepository;

  public SeasonPassPortalService(TicketRepository ticketRepository) {
    this.ticketRepository = ticketRepository;
  }

  public SeasonPassPortalResponseDto getMySeasonPassPortal(Long userId) {
    if (userId == null) {
      throw new BusinessException(CommonErrorCode.UNAUTHORIZED);
    }

    List<SeasonPassTicketResponseDto> tickets =
        ticketRepository.findSeasonPassTicketsByUserId(userId).stream()
            .map(this::toResponse)
            .toList();
    int usedCount = (int) tickets.stream().filter(SeasonPassTicketResponseDto::used).count();
    return new SeasonPassPortalResponseDto(
        tickets.size(), usedCount, tickets.size() - usedCount, tickets);
  }

  private SeasonPassTicketResponseDto toResponse(Ticket ticket) {
    var reservation = ticket.getReservation();
    var game = reservation.getGame();
    var seat = reservation.getSeat();
    boolean transferable = ticket.getStatus() == TicketStatus.ISSUED && ticket.supportsMobileQr();
    return new SeasonPassTicketResponseDto(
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
        ticket.getStatus() == TicketStatus.CHECKED_IN,
        transferable,
        transferable ? "모바일 QR 시즌권 티켓은 경기 전까지 선물할 수 있습니다." : "사용 완료 또는 종이 수령 티켓은 양도할 수 없습니다.");
  }
}

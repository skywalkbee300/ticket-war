package com.ticketwar.backend.membership.service;

import com.ticketwar.backend.global.exception.BusinessException;
import com.ticketwar.backend.global.exception.CommonErrorCode;
import com.ticketwar.backend.membership.dto.SeasonPassPortalResponseDto;
import com.ticketwar.backend.membership.dto.SeasonPassTicketResponseDto;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class SeasonPassPortalService {

  private final SeasonPassTicketProjectionPort ticketProjectionPort;

  public SeasonPassPortalService(SeasonPassTicketProjectionPort ticketProjectionPort) {
    this.ticketProjectionPort = ticketProjectionPort;
  }

  public SeasonPassPortalResponseDto getMySeasonPassPortal(Long userId) {
    if (userId == null) {
      throw new BusinessException(CommonErrorCode.UNAUTHORIZED);
    }

    List<SeasonPassTicketResponseDto> tickets =
        ticketProjectionPort.findByOwnerUserId(userId).stream().map(this::toResponse).toList();
    int usedCount = (int) tickets.stream().filter(SeasonPassTicketResponseDto::used).count();
    return new SeasonPassPortalResponseDto(
        tickets.size(), usedCount, tickets.size() - usedCount, tickets);
  }

  private SeasonPassTicketResponseDto toResponse(SeasonPassTicketProjection ticket) {
    boolean transferable = "ISSUED".equals(ticket.ticketStatus()) && ticket.mobileQr();
    return new SeasonPassTicketResponseDto(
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
        ticket.ticketStatus(),
        "CHECKED_IN".equals(ticket.ticketStatus()),
        transferable,
        transferable ? "모바일 QR 시즌권 티켓은 경기 전까지 선물할 수 있습니다." : "사용 완료 또는 종이 수령 티켓은 양도할 수 없습니다.");
  }
}

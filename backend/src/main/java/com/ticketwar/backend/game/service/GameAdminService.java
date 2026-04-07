package com.ticketwar.backend.game.service;

import com.ticketwar.backend.game.dto.AdminGameListResponseDto;
import com.ticketwar.backend.game.dto.AdminGameResponseDto;
import com.ticketwar.backend.game.dto.AdminGameUpsertRequestDto;
import com.ticketwar.backend.game.dto.AdminSeatBatchUpsertRequestDto;
import com.ticketwar.backend.game.dto.AdminSeatBatchUpsertResponseDto;
import com.ticketwar.backend.game.dto.AdminSeatGradePriceUpdateRequestDto;
import com.ticketwar.backend.game.dto.AdminSeatGradePriceUpdateResponseDto;
import com.ticketwar.backend.game.dto.AdminSeatListResponseDto;
import com.ticketwar.backend.game.dto.AdminSeatResponseDto;
import com.ticketwar.backend.game.dto.AdminSeatUpsertItemRequestDto;
import com.ticketwar.backend.game.entity.Game;
import com.ticketwar.backend.game.entity.Seat;
import com.ticketwar.backend.game.entity.SeatStatus;
import com.ticketwar.backend.game.exception.GameErrorCode;
import com.ticketwar.backend.game.repository.GameRepository;
import com.ticketwar.backend.game.repository.SeatRepository;
import com.ticketwar.backend.global.exception.BusinessException;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class GameAdminService {

  private final GameRepository gameRepository;
  private final SeatRepository seatRepository;

  public GameAdminService(GameRepository gameRepository, SeatRepository seatRepository) {
    this.gameRepository = gameRepository;
    this.seatRepository = seatRepository;
  }

  @Transactional(readOnly = true)
  public AdminGameListResponseDto getGames() {
    List<AdminGameResponseDto> games =
        gameRepository.findAllByOrderByStartsAtAsc().stream().map(this::toGameResponse).toList();
    return new AdminGameListResponseDto(games);
  }

  public AdminGameResponseDto createGame(AdminGameUpsertRequestDto request) {
    Game game =
        Game.create(
            request.homeTeam().trim(),
            request.awayTeam().trim(),
            request.startsAt(),
            request.stadiumName().trim());
    return toGameResponse(gameRepository.save(game));
  }

  public AdminGameResponseDto updateGame(Long gameId, AdminGameUpsertRequestDto request) {
    Game game = getGame(gameId);
    game.updateBasicInfo(
        request.homeTeam().trim(),
        request.awayTeam().trim(),
        request.startsAt(),
        request.stadiumName().trim());
    return toGameResponse(game);
  }

  @Transactional(readOnly = true)
  public AdminSeatListResponseDto getSeats(Long gameId) {
    getGame(gameId);
    List<AdminSeatResponseDto> seats =
        seatRepository.findAllByGameIdOrderBySectionAscRowLabelAscSeatNumberAsc(gameId).stream()
            .map(this::toSeatResponse)
            .toList();
    return new AdminSeatListResponseDto(gameId, seats);
  }

  public AdminSeatBatchUpsertResponseDto upsertSeats(
      Long gameId, AdminSeatBatchUpsertRequestDto request) {
    Game game = getGame(gameId);
    int createdCount = 0;
    int updatedCount = 0;

    for (AdminSeatUpsertItemRequestDto item : request.seats()) {
      String normalizedSection = item.section().trim();
      String normalizedRowLabel = item.rowLabel().trim();

      if (item.seatId() != null) {
        Seat seat = getSeatInGame(gameId, item.seatId());
        seat.updateInventoryInfo(
            normalizedSection, normalizedRowLabel, item.seatNumber(), item.grade(), item.price());
        updatedCount++;
        continue;
      }

      Seat existing =
          seatRepository
              .findByGameIdAndSectionAndRowLabelAndSeatNumber(
                  gameId, normalizedSection, normalizedRowLabel, item.seatNumber())
              .orElse(null);

      if (existing == null) {
        Seat createdSeat =
            Seat.create(
                game,
                normalizedSection,
                normalizedRowLabel,
                item.seatNumber(),
                item.grade(),
                item.price(),
                SeatStatus.AVAILABLE);
        seatRepository.save(createdSeat);
        createdCount++;
      } else {
        existing.updateInventoryInfo(
            normalizedSection, normalizedRowLabel, item.seatNumber(), item.grade(), item.price());
        updatedCount++;
      }
    }

    List<AdminSeatResponseDto> seats =
        seatRepository.findAllByGameIdOrderBySectionAscRowLabelAscSeatNumberAsc(gameId).stream()
            .map(this::toSeatResponse)
            .toList();

    return new AdminSeatBatchUpsertResponseDto(gameId, createdCount, updatedCount, seats);
  }

  public AdminSeatGradePriceUpdateResponseDto updateSeatPriceByGrade(
      Long gameId, AdminSeatGradePriceUpdateRequestDto request) {
    getGame(gameId);

    List<Seat> seats = seatRepository.findAllByGameIdAndGrade(gameId, request.grade());
    for (Seat seat : seats) {
      seat.updatePrice(request.price());
    }

    return new AdminSeatGradePriceUpdateResponseDto(
        gameId, request.grade().name(), request.price(), seats.size());
  }

  private Game getGame(Long gameId) {
    return gameRepository
        .findById(gameId)
        .orElseThrow(() -> new BusinessException(GameErrorCode.GAME_NOT_FOUND));
  }

  private Seat getSeatInGame(Long gameId, Long seatId) {
    Seat seat =
        seatRepository
            .findById(seatId)
            .orElseThrow(() -> new BusinessException(GameErrorCode.SEAT_NOT_FOUND));
    if (!seat.getGame().getId().equals(gameId)) {
      throw new BusinessException(GameErrorCode.SEAT_NOT_FOUND);
    }
    return seat;
  }

  private AdminGameResponseDto toGameResponse(Game game) {
    return new AdminGameResponseDto(
        game.getId(),
        game.getHomeTeam(),
        game.getAwayTeam(),
        game.getStartsAt(),
        game.getStadiumName());
  }

  private AdminSeatResponseDto toSeatResponse(Seat seat) {
    return new AdminSeatResponseDto(
        seat.getId(),
        seat.getSection(),
        seat.getRowLabel(),
        seat.getSeatNumber(),
        seat.getGrade().name(),
        seat.getPrice(),
        seat.getStatus().name());
  }
}

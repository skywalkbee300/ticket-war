package com.ticketwar.backend.game.service;

import com.ticketwar.backend.game.dto.GameListResponseDto;
import com.ticketwar.backend.game.dto.GameSummaryResponseDto;
import com.ticketwar.backend.game.dto.SeatListResponseDto;
import com.ticketwar.backend.game.dto.SeatResponseDto;
import com.ticketwar.backend.game.entity.Game;
import com.ticketwar.backend.game.entity.Seat;
import com.ticketwar.backend.game.exception.GameErrorCode;
import com.ticketwar.backend.game.repository.GameRepository;
import com.ticketwar.backend.game.repository.SeatRepository;
import com.ticketwar.backend.global.exception.BusinessException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@Transactional(readOnly = true)
public class GameQueryService {

    private final GameRepository gameRepository;
    private final SeatRepository seatRepository;

    public GameQueryService(GameRepository gameRepository, SeatRepository seatRepository) {
        this.gameRepository = gameRepository;
        this.seatRepository = seatRepository;
    }

    public GameListResponseDto getGames() {
        List<GameSummaryResponseDto> games = gameRepository.findAllByOrderByStartsAtAsc().stream()
                .map(this::toGameSummary)
                .toList();

        return new GameListResponseDto(games);
    }

    public SeatListResponseDto getSeats(Long gameId) {
        if (!gameRepository.existsById(gameId)) {
            throw new BusinessException(GameErrorCode.GAME_NOT_FOUND);
        }

        List<SeatResponseDto> seats = seatRepository.findAllByGameIdOrderBySectionAscRowLabelAscSeatNumberAsc(gameId)
                .stream()
                .map(this::toSeatResponse)
                .toList();

        return new SeatListResponseDto(gameId, seats);
    }

    private GameSummaryResponseDto toGameSummary(Game game) {
        return new GameSummaryResponseDto(
                game.getId(),
                game.getHomeTeam(),
                game.getAwayTeam(),
                game.getStartsAt(),
                game.getStadiumName()
        );
    }

    private SeatResponseDto toSeatResponse(Seat seat) {
        return new SeatResponseDto(
                seat.getId(),
                seat.getSection(),
                seat.getRowLabel(),
                seat.getSeatNumber(),
                seat.getGrade().name(),
                seat.getPrice(),
                seat.getStatus().name()
        );
    }
}

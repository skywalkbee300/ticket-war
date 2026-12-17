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
import com.ticketwar.backend.global.cache.OpsCacheNames;
import com.ticketwar.backend.global.exception.BusinessException;
import com.ticketwar.backend.pricing.entity.PricingPolicy;
import com.ticketwar.backend.pricing.service.PricingPolicyService;
import com.ticketwar.backend.pricing.service.PricingQuote;
import com.ticketwar.backend.reservation.entity.Reservation;
import com.ticketwar.backend.reservation.entity.ReservationStatus;
import com.ticketwar.backend.reservation.repository.ReservationRepository;
import com.ticketwar.backend.reservation.service.ReservationPolicyService;
import com.ticketwar.backend.reservation.service.ReservationPolicySnapshot;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class GameQueryService {
  private static final List<ReservationStatus> ACTIVE_HOLD_STATUSES =
      List.of(ReservationStatus.HOLDING, ReservationStatus.PAYMENT_PENDING);

  private final GameRepository gameRepository;
  private final SeatRepository seatRepository;
  private final ReservationRepository reservationRepository;
  private final ReservationPolicyService reservationPolicyService;
  private final PricingPolicyService pricingPolicyService;
  private final Clock clock;
  private final SeasonSeatProtectionPort seasonSeats;
  private final SeatOccupancyPort seatOccupancy;

  public GameQueryService(
      GameRepository gameRepository,
      SeatRepository seatRepository,
      ReservationRepository reservationRepository,
      ReservationPolicyService reservationPolicyService,
      PricingPolicyService pricingPolicyService,
      Clock clock,
      SeasonSeatProtectionPort seasonSeats,
      SeatOccupancyPort seatOccupancy) {
    this.gameRepository = gameRepository;
    this.seatRepository = seatRepository;
    this.reservationRepository = reservationRepository;
    this.reservationPolicyService = reservationPolicyService;
    this.pricingPolicyService = pricingPolicyService;
    this.clock = clock;
    this.seasonSeats = seasonSeats;
    this.seatOccupancy = seatOccupancy;
  }

  @Cacheable(cacheNames = OpsCacheNames.GAME_LIST)
  public GameListResponseDto getGames() {
    List<GameSummaryResponseDto> games =
        gameRepository.findAllByOrderByStartsAtAsc().stream().map(this::toGameSummary).toList();

    return new GameListResponseDto(games);
  }

  public SeatListResponseDto getSeats(Long gameId, Long userId) {
    Game game =
        gameRepository
            .findById(gameId)
            .orElseThrow(() -> new BusinessException(GameErrorCode.GAME_NOT_FOUND));
    ReservationPolicySnapshot policy = reservationPolicyService.resolveForGame(game);

    OffsetDateTime now = OffsetDateTime.now(clock);
    List<PricingPolicy> activePricingPolicies = pricingPolicyService.getActivePolicies();

    List<Seat> catalog =
        seatRepository.findAllByGameIdOrderBySectionAscRowLabelAscSeatNumberAsc(gameId);
    Map<Long, Long> seasonOwners = seasonSeats.syncAndFindOwners(catalog);
    var remoteOccupancy = seatOccupancy.find(gameId, userId);
    if (remoteOccupancy.isPresent()
        && catalog.stream().anyMatch(seat -> !remoteOccupancy.get().containsKey(seat.getId())))
      throw new BusinessException(
          com.ticketwar.backend.global.exception.CommonErrorCode.UPSTREAM_SERVICE_UNAVAILABLE);
    Map<Long, Reservation> activeHoldBySeatId =
        remoteOccupancy.isPresent()
            ? Map.of()
            : reservationRepository.findActiveGameHolds(gameId, ACTIVE_HOLD_STATUSES, now).stream()
                .collect(
                    Collectors.toMap(
                        reservation -> reservation.getSeat().getId(),
                        Function.identity(),
                        (first, ignored) -> first));
    List<SeatResponseDto> seats =
        catalog.stream()
            .map(
                seat ->
                    toSeatResponse(
                        seat,
                        userId,
                        activeHoldBySeatId.get(seat.getId()),
                        activePricingPolicies,
                        seasonOwners.containsKey(seat.getId()),
                        remoteOccupancy.map(rows -> rows.get(seat.getId())).orElse(null)))
            .toList();

    return new SeatListResponseDto(
        gameId,
        policy.cancellationDeadlineMinutesBeforeGame(),
        game.getStatus().name(),
        game.getStatusReason(),
        seats);
  }

  private GameSummaryResponseDto toGameSummary(Game game) {
    var policy = reservationPolicyService.resolveForGame(game);
    var open =
        com.ticketwar.backend.reservation.service.BaseballBookingSchedule.generalOpenAt(
            game.getStartsAt(), policy.openMinutesBeforeGame());
    return new GameSummaryResponseDto(
        game.getId(),
        game.getHomeTeam(),
        game.getAwayTeam(),
        game.getStartsAt(),
        game.getStadiumName(),
        game.getStatus().name(),
        game.getStatusReason(),
        open,
        open.minusHours(1),
        game.getStartsAt().minusMinutes(policy.closeMinutesBeforeGame()));
  }

  private SeatResponseDto toSeatResponse(
      Seat seat,
      Long userId,
      Reservation activeHold,
      List<PricingPolicy> activePricingPolicies,
      boolean seasonReserved,
      SeatOccupancyPort.Occupancy occupancy) {
    boolean blocked =
        seasonReserved
            || seat.getStatus() == com.ticketwar.backend.game.entity.SeatStatus.ADMIN_HELD;
    boolean heldByMe =
        activeHold != null && userId != null && activeHold.getUserId().equals(userId);
    PricingQuote pricingQuote =
        pricingPolicyService.quoteDefaultWithPolicies(seat.getGame(), seat, activePricingPolicies);

    return new SeatResponseDto(
        seat.getId(),
        seat.getSection(),
        seat.getRowLabel(),
        seat.getSeatNumber(),
        seat.getGrade().name(),
        pricingQuote.finalPrice(),
        pricingQuote.basePrice(),
        pricingQuote.discountAmount(),
        pricingQuote.ticketType().name(),
        pricingQuote.policyName(),
        blocked ? "ADMIN_HELD" : occupancy == null ? seat.getStatus().name() : occupancy.status(),
        !blocked && (occupancy == null ? heldByMe : occupancy.heldByMe()),
        occupancy == null
            ? activeHold == null ? null : activeHold.getId()
            : occupancy.holdReservationId(),
        occupancy == null
            ? activeHold == null ? null : activeHold.getHoldExpiresAt()
            : occupancy.holdExpiresAt());
  }
}

package com.ticketwar.backend.game.service;

import com.ticketwar.backend.game.dto.AdminGameCancelRequestDto;
import com.ticketwar.backend.game.dto.AdminGameListResponseDto;
import com.ticketwar.backend.game.dto.AdminGameOperationResponseDto;
import com.ticketwar.backend.game.dto.AdminGamePostponeRequestDto;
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
import com.ticketwar.backend.game.entity.GameStatus;
import com.ticketwar.backend.game.entity.Seat;
import com.ticketwar.backend.game.entity.SeatStatus;
import com.ticketwar.backend.game.exception.GameErrorCode;
import com.ticketwar.backend.game.repository.GameRepository;
import com.ticketwar.backend.game.repository.SeatRepository;
import com.ticketwar.backend.global.cache.OpsCacheNames;
import com.ticketwar.backend.global.exception.BusinessException;
import com.ticketwar.backend.global.exception.CommonErrorCode;
import com.ticketwar.backend.integration.notification.NotificationRequestPort;
import com.ticketwar.backend.integration.reportingservice.ReportingProjectionSyncService;
import com.ticketwar.backend.payment.dto.PaymentBatchResultResponseDto;
import com.ticketwar.backend.payment.entity.Payment;
import com.ticketwar.backend.payment.entity.PaymentStatus;
import com.ticketwar.backend.payment.repository.PaymentRepository;
import com.ticketwar.backend.payment.service.PaymentService;
import com.ticketwar.backend.reservation.entity.ReservationStatus;
import com.ticketwar.backend.reservation.repository.ReservationRepository;
import java.util.List;
import java.util.Locale;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class GameAdminService {

  private final GameRepository gameRepository;
  private final SeatRepository seatRepository;
  private final PaymentRepository paymentRepository;
  private final PaymentService paymentService;
  private final ReservationRepository reservationRepository;
  private final NotificationRequestPort notificationRequestPort;
  private final ReportingProjectionSyncService reportingProjectionSyncService;

  public GameAdminService(
      GameRepository gameRepository,
      SeatRepository seatRepository,
      PaymentRepository paymentRepository,
      PaymentService paymentService,
      ReservationRepository reservationRepository,
      NotificationRequestPort notificationRequestPort,
      ReportingProjectionSyncService reportingProjectionSyncService) {
    this.gameRepository = gameRepository;
    this.seatRepository = seatRepository;
    this.paymentRepository = paymentRepository;
    this.paymentService = paymentService;
    this.reservationRepository = reservationRepository;
    this.notificationRequestPort = notificationRequestPort;
    this.reportingProjectionSyncService = reportingProjectionSyncService;
  }

  @Transactional(readOnly = true)
  public AdminGameListResponseDto getGames() {
    List<AdminGameResponseDto> games =
        gameRepository.findAllByOrderByStartsAtAsc().stream().map(this::toGameResponse).toList();
    return new AdminGameListResponseDto(games);
  }

  @CacheEvict(cacheNames = OpsCacheNames.GAME_LIST, allEntries = true)
  public AdminGameResponseDto createGame(AdminGameUpsertRequestDto request) {
    Game game =
        Game.create(
            request.homeTeam().trim(),
            request.awayTeam().trim(),
            request.startsAt(),
            request.stadiumName().trim());
    applyOptionalStatus(game, request.status(), request.statusReason(), request.startsAt());
    Game savedGame = gameRepository.save(game);
    reportingProjectionSyncService.syncGameAfterCommit(savedGame);
    return toGameResponse(savedGame);
  }

  @CacheEvict(cacheNames = OpsCacheNames.GAME_LIST, allEntries = true)
  public AdminGameResponseDto updateGame(Long gameId, AdminGameUpsertRequestDto request) {
    Game game = getGame(gameId);
    game.updateBasicInfo(
        request.homeTeam().trim(),
        request.awayTeam().trim(),
        request.startsAt(),
        request.stadiumName().trim());
    applyOptionalStatus(game, request.status(), request.statusReason(), request.startsAt());
    reportingProjectionSyncService.syncGameAfterCommit(game);
    paymentService.syncGamePaymentSnapshots(gameId);
    return toGameResponse(game);
  }

  @CacheEvict(cacheNames = OpsCacheNames.GAME_LIST, allEntries = true)
  public AdminGameOperationResponseDto cancelGame(
      Long adminId, Long gameId, AdminGameCancelRequestDto request) {
    if (adminId == null) {
      throw new BusinessException(CommonErrorCode.UNAUTHORIZED);
    }
    Game game = getGame(gameId);
    String reason = normalizeRequiredReason(request.reason());

    if (game.getStatus() == GameStatus.CANCELED) {
      return new AdminGameOperationResponseDto(toGameResponse(game), "CANCEL", 0, 0, 0, 0, 0);
    }

    List<Payment> candidates =
        paymentRepository.findGameCancellationCandidates(
            gameId,
            List.of(PaymentStatus.READY, PaymentStatus.SUCCESS),
            List.of(ReservationStatus.PAYMENT_PENDING, ReservationStatus.CONFIRMED));
    int refundedCount =
        (int)
            candidates.stream()
                .filter(payment -> payment.getStatus() == PaymentStatus.SUCCESS)
                .count();
    List<Long> affectedUserIds =
        candidates.stream()
            .map(payment -> payment.getReservation().getUserId())
            .distinct()
            .toList();
    List<String> paymentRequestIds =
        candidates.stream().map(Payment::getPaymentRequestId).distinct().toList();

    PaymentBatchResultResponseDto result =
        paymentRequestIds.isEmpty()
            ? new PaymentBatchResultResponseDto(List.of())
            : paymentService.cancelBatchByAdmin(adminId, paymentRequestIds, reason);

    game.cancel(reason);
    reportingProjectionSyncService.syncGameAfterCommit(game);
    notificationRequestPort.notifyGameCanceled(game, affectedUserIds, reason);
    return new AdminGameOperationResponseDto(
        toGameResponse(game),
        "CANCEL",
        paymentRequestIds.size(),
        result.payments().size(),
        refundedCount,
        refundedCount,
        paymentRequestIds.size() - result.payments().size());
  }

  @CacheEvict(cacheNames = OpsCacheNames.GAME_LIST, allEntries = true)
  public AdminGameOperationResponseDto postponeGame(
      Long adminId, Long gameId, AdminGamePostponeRequestDto request) {
    if (adminId == null) {
      throw new BusinessException(CommonErrorCode.UNAUTHORIZED);
    }
    Game game = getGame(gameId);
    if (game.getStatus() == GameStatus.CANCELED) {
      throw new BusinessException(CommonErrorCode.INVALID_REQUEST);
    }
    String reason = normalizeRequiredReason(request.reason());
    List<Long> affectedUserIds =
        reservationRepository.findDistinctUserIdsByGameIdAndStatuses(
            gameId, List.of(ReservationStatus.PAYMENT_PENDING, ReservationStatus.CONFIRMED));
    game.postpone(request.startsAt(), reason);
    reportingProjectionSyncService.syncGameAfterCommit(game);
    paymentService.syncGamePaymentSnapshots(gameId);
    notificationRequestPort.notifyGamePostponed(game, affectedUserIds, reason);
    return new AdminGameOperationResponseDto(toGameResponse(game), "POSTPONE", 0, 0, 0, 0, 0);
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

    List<Seat> persistedSeats =
        seatRepository.findAllByGameIdOrderBySectionAscRowLabelAscSeatNumberAsc(gameId);
    reportingProjectionSyncService.syncSeatsAfterCommit(persistedSeats);
    List<AdminSeatResponseDto> seats = persistedSeats.stream().map(this::toSeatResponse).toList();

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
        game.getStadiumName(),
        game.getStatus().name(),
        game.getStatusReason());
  }

  private void applyOptionalStatus(
      Game game, String status, String statusReason, java.time.OffsetDateTime startsAt) {
    if (status == null || status.isBlank()) {
      return;
    }
    GameStatus parsedStatus = parseStatus(status);
    String normalizedReason = normalizeOptionalReason(statusReason);
    switch (parsedStatus) {
      case SCHEDULED -> game.markScheduled(normalizedReason);
      case POSTPONED ->
          game.postpone(startsAt, normalizedReason == null ? "경기 일정 변경" : normalizedReason);
      case CANCELED -> throw new BusinessException(CommonErrorCode.INVALID_REQUEST);
    }
  }

  private GameStatus parseStatus(String status) {
    try {
      return GameStatus.valueOf(status.trim().toUpperCase(Locale.ROOT));
    } catch (IllegalArgumentException exception) {
      throw new BusinessException(CommonErrorCode.INVALID_REQUEST);
    }
  }

  private String normalizeRequiredReason(String reason) {
    if (reason == null || reason.isBlank()) {
      throw new BusinessException(CommonErrorCode.INVALID_REQUEST);
    }
    return reason.trim();
  }

  private String normalizeOptionalReason(String reason) {
    if (reason == null || reason.isBlank()) {
      return null;
    }
    return reason.trim();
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

package com.ticketwar.backend.game.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.ticketwar.backend.game.dto.AdminGameCancelRequestDto;
import com.ticketwar.backend.game.dto.AdminGamePostponeRequestDto;
import com.ticketwar.backend.game.dto.AdminGameUpsertRequestDto;
import com.ticketwar.backend.game.dto.AdminSeatBatchUpsertRequestDto;
import com.ticketwar.backend.game.dto.AdminSeatGradePriceUpdateRequestDto;
import com.ticketwar.backend.game.dto.AdminSeatUpsertItemRequestDto;
import com.ticketwar.backend.game.entity.Game;
import com.ticketwar.backend.game.entity.GameStatus;
import com.ticketwar.backend.game.entity.Seat;
import com.ticketwar.backend.game.entity.SeatGrade;
import com.ticketwar.backend.game.entity.SeatStatus;
import com.ticketwar.backend.game.exception.GameErrorCode;
import com.ticketwar.backend.game.repository.GameRepository;
import com.ticketwar.backend.game.repository.SeatRepository;
import com.ticketwar.backend.global.exception.BusinessException;
import com.ticketwar.backend.integration.notification.NotificationRequestPort;
import com.ticketwar.backend.integration.reportingservice.ReportingProjectionSyncService;
import com.ticketwar.backend.payment.dto.PaymentBatchResultResponseDto;
import com.ticketwar.backend.payment.dto.PaymentResultResponseDto;
import com.ticketwar.backend.payment.entity.PaymentStatus;
import com.ticketwar.backend.payment.repository.PaymentRepository;
import com.ticketwar.backend.payment.service.PaymentService;
import com.ticketwar.backend.reservation.entity.Reservation;
import com.ticketwar.backend.reservation.entity.ReservationStatus;
import com.ticketwar.backend.reservation.repository.ReservationRepository;
import com.ticketwar.backend.support.DomainFixtures;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class GameAdminServiceTest {

  @Mock private GameRepository gameRepository;
  @Mock private SeatRepository seatRepository;
  @Mock private PaymentRepository paymentRepository;
  @Mock private PaymentService paymentService;
  @Mock private ReservationRepository reservationRepository;
  @Mock private NotificationRequestPort notificationRequestPort;
  @Mock private ReportingProjectionSyncService reportingProjectionSyncService;

  private GameAdminService service;

  @BeforeEach
  void setUp() {
    service =
        new GameAdminService(
            gameRepository,
            seatRepository,
            paymentRepository,
            paymentService,
            reservationRepository,
            notificationRequestPort,
            reportingProjectionSyncService);
  }

  @Test
  void getGames_shouldReturnMappedStatuses() {
    Game scheduledGame = DomainFixtures.game(1L);
    Game postponedGame = DomainFixtures.game(2L);
    postponedGame.postpone(OffsetDateTime.parse("2026-06-02T18:30:00+09:00"), "우천 연기");
    when(gameRepository.findAllByOrderByStartsAtAsc())
        .thenReturn(List.of(scheduledGame, postponedGame));

    var response = service.getGames();

    assertEquals(2, response.games().size());
    assertEquals("SCHEDULED", response.games().get(0).status());
    assertEquals("POSTPONED", response.games().get(1).status());
    assertEquals("우천 연기", response.games().get(1).statusReason());
  }

  @Test
  void createGame_shouldPersistAndReturnResponse() {
    AdminGameUpsertRequestDto request =
        new AdminGameUpsertRequestDto(
            "두산 베어스", "LG 트윈스", OffsetDateTime.parse("2026-05-01T18:30:00+09:00"), "잠실 야구장");

    when(gameRepository.save(any(Game.class)))
        .thenAnswer(
            invocation -> {
              Game game = invocation.getArgument(0);
              ReflectionTestUtils.setField(game, "id", 10L);
              return game;
            });

    var response = service.createGame(request);

    assertEquals(10L, response.gameId());
    assertEquals("두산 베어스", response.homeTeam());
  }

  @Test
  void updateGame_shouldUpdateBasicInfo() {
    Long gameId = 1L;
    Game game = DomainFixtures.game(gameId);
    when(gameRepository.findById(gameId)).thenReturn(Optional.of(game));

    var response =
        service.updateGame(
            gameId,
            new AdminGameUpsertRequestDto(
                "기아 타이거즈",
                "삼성 라이온즈",
                OffsetDateTime.parse("2026-06-01T18:30:00+09:00"),
                "광주 기아 챔피언스필드"));

    assertEquals("기아 타이거즈", response.homeTeam());
    assertEquals("삼성 라이온즈", response.awayTeam());
    assertEquals("광주 기아 챔피언스필드", response.stadiumName());
  }

  @Test
  void updateGame_shouldApplyPostponedStatus_whenStatusProvided() {
    Long gameId = 1L;
    Game game = DomainFixtures.game(gameId);
    when(gameRepository.findById(gameId)).thenReturn(Optional.of(game));

    var response =
        service.updateGame(
            gameId,
            new AdminGameUpsertRequestDto(
                "기아 타이거즈",
                "삼성 라이온즈",
                OffsetDateTime.parse("2026-06-02T18:30:00+09:00"),
                "광주 기아 챔피언스필드",
                "POSTPONED",
                "우천 연기"));

    assertEquals("POSTPONED", response.status());
    assertEquals("우천 연기", response.statusReason());
    assertEquals(GameStatus.POSTPONED, game.getStatus());
  }

  @Test
  void updateGame_shouldApplyScheduledStatus_whenStatusProvided() {
    Long gameId = 1L;
    Game game = DomainFixtures.game(gameId);
    game.postpone(OffsetDateTime.parse("2026-06-02T18:30:00+09:00"), "우천 연기");
    when(gameRepository.findById(gameId)).thenReturn(Optional.of(game));

    var response =
        service.updateGame(
            gameId,
            new AdminGameUpsertRequestDto(
                "기아 타이거즈",
                "삼성 라이온즈",
                OffsetDateTime.parse("2026-06-02T18:30:00+09:00"),
                "광주 기아 챔피언스필드",
                "SCHEDULED",
                null));

    assertEquals("SCHEDULED", response.status());
    assertEquals(GameStatus.SCHEDULED, game.getStatus());
  }

  @Test
  void updateGame_shouldThrowWhenStatusIsInvalid() {
    Long gameId = 1L;
    Game game = DomainFixtures.game(gameId);
    when(gameRepository.findById(gameId)).thenReturn(Optional.of(game));

    assertThrows(
        BusinessException.class,
        () ->
            service.updateGame(
                gameId,
                new AdminGameUpsertRequestDto(
                    "기아 타이거즈",
                    "삼성 라이온즈",
                    OffsetDateTime.parse("2026-06-02T18:30:00+09:00"),
                    "광주 기아 챔피언스필드",
                    "DELAYED",
                    "잘못된 상태")));
  }

  @Test
  void updateGame_shouldThrowWhenStatusIsCanceled() {
    Long gameId = 1L;
    Game game = DomainFixtures.game(gameId);
    when(gameRepository.findById(gameId)).thenReturn(Optional.of(game));

    assertThrows(
        BusinessException.class,
        () ->
            service.updateGame(
                gameId,
                new AdminGameUpsertRequestDto(
                    "기아 타이거즈",
                    "삼성 라이온즈",
                    OffsetDateTime.parse("2026-06-02T18:30:00+09:00"),
                    "광주 기아 챔피언스필드",
                    "CANCELED",
                    "우천 취소")));
  }

  @Test
  void cancelGame_shouldCancelCandidatePaymentsAndMarkGameCancelled() {
    Long adminId = 9L;
    Long gameId = 1L;
    Game game = DomainFixtures.game(gameId);
    Seat seat = DomainFixtures.seat(10L, game, SeatStatus.BOOKED);
    Reservation reservation =
        DomainFixtures.reservation(
            100L, 7L, game, seat, ReservationStatus.CONFIRMED, OffsetDateTime.now().plusMinutes(5));
    var payment =
        DomainFixtures.payment(200L, reservation, "pay_1", "idem_1", 100000, PaymentStatus.SUCCESS);

    when(gameRepository.findById(gameId)).thenReturn(Optional.of(game));
    when(paymentRepository.findGameCancellationCandidates(eq(gameId), anyList(), anyList()))
        .thenReturn(List.of(payment));
    when(paymentService.cancelBatchByAdmin(adminId, List.of("pay_1"), "우천 취소"))
        .thenReturn(
            new PaymentBatchResultResponseDto(
                List.of(
                    new PaymentResultResponseDto(
                        "pay_1", "CANCELLED", "CANCELLED", "AVAILABLE", OffsetDateTime.now()))));

    var response = service.cancelGame(adminId, gameId, new AdminGameCancelRequestDto("우천 취소"));

    assertEquals("CANCELED", response.game().status());
    assertEquals(1, response.targetPaymentCount());
    assertEquals(1, response.cancelledPaymentCount());
    assertEquals(1, response.refundedPaymentCount());
    assertEquals(GameStatus.CANCELED, game.getStatus());
    verify(paymentService).cancelBatchByAdmin(adminId, List.of("pay_1"), "우천 취소");
    verify(notificationRequestPort).notifyGameCanceled(game, List.of(7L), "우천 취소");
  }

  @Test
  void cancelGame_shouldBeIdempotentWhenGameAlreadyCancelled() {
    Long adminId = 9L;
    Long gameId = 1L;
    Game game = DomainFixtures.game(gameId);
    game.cancel("이미 취소됨");
    when(gameRepository.findById(gameId)).thenReturn(Optional.of(game));

    var response = service.cancelGame(adminId, gameId, new AdminGameCancelRequestDto("우천 취소"));

    assertEquals("CANCELED", response.game().status());
    assertEquals(0, response.targetPaymentCount());
    verifyNoInteractions(paymentRepository, paymentService, notificationRequestPort);
  }

  @Test
  void cancelGame_shouldMarkGameCancelledWhenNoPaymentCandidates() {
    Long adminId = 9L;
    Long gameId = 1L;
    Game game = DomainFixtures.game(gameId);
    when(gameRepository.findById(gameId)).thenReturn(Optional.of(game));
    when(paymentRepository.findGameCancellationCandidates(eq(gameId), anyList(), anyList()))
        .thenReturn(List.of());

    var response = service.cancelGame(adminId, gameId, new AdminGameCancelRequestDto("우천 취소"));

    assertEquals("CANCELED", response.game().status());
    assertEquals(0, response.cancelledPaymentCount());
    assertEquals(GameStatus.CANCELED, game.getStatus());
    verifyNoInteractions(paymentService);
    verify(notificationRequestPort).notifyGameCanceled(game, List.of(), "우천 취소");
  }

  @Test
  void cancelGame_shouldThrowWhenAdminIdIsNull() {
    BusinessException exception =
        assertThrows(
            BusinessException.class,
            () -> service.cancelGame(null, 1L, new AdminGameCancelRequestDto("우천 취소")));

    assertEquals(
        com.ticketwar.backend.global.exception.CommonErrorCode.UNAUTHORIZED,
        exception.getErrorCode());
  }

  @Test
  void postponeGame_shouldKeepReservationsAndUpdateGameStatus() {
    Long adminId = 9L;
    Long gameId = 1L;
    Game game = DomainFixtures.game(gameId);
    OffsetDateTime nextStartsAt = OffsetDateTime.parse("2026-06-03T18:30:00+09:00");
    when(gameRepository.findById(gameId)).thenReturn(Optional.of(game));
    when(reservationRepository.findDistinctUserIdsByGameIdAndStatuses(eq(gameId), anyList()))
        .thenReturn(List.of(7L, 8L));

    var response =
        service.postponeGame(
            adminId, gameId, new AdminGamePostponeRequestDto(nextStartsAt, "우천 연기"));

    assertEquals("POSTPONED", response.game().status());
    assertEquals(nextStartsAt, response.game().startsAt());
    assertEquals(0, response.cancelledPaymentCount());
    assertEquals(GameStatus.POSTPONED, game.getStatus());
    verify(notificationRequestPort).notifyGamePostponed(game, List.of(7L, 8L), "우천 연기");
  }

  @Test
  void postponeGame_shouldThrowWhenGameAlreadyCancelled() {
    Long adminId = 9L;
    Long gameId = 1L;
    Game game = DomainFixtures.game(gameId);
    game.cancel("우천 취소");
    when(gameRepository.findById(gameId)).thenReturn(Optional.of(game));

    BusinessException exception =
        assertThrows(
            BusinessException.class,
            () ->
                service.postponeGame(
                    adminId,
                    gameId,
                    new AdminGamePostponeRequestDto(
                        OffsetDateTime.parse("2026-06-03T18:30:00+09:00"), "우천 연기")));

    assertEquals(
        com.ticketwar.backend.global.exception.CommonErrorCode.INVALID_REQUEST,
        exception.getErrorCode());
  }

  @Test
  void postponeGame_shouldThrowWhenAdminIdIsNull() {
    BusinessException exception =
        assertThrows(
            BusinessException.class,
            () ->
                service.postponeGame(
                    null,
                    1L,
                    new AdminGamePostponeRequestDto(
                        OffsetDateTime.parse("2026-06-03T18:30:00+09:00"), "우천 연기")));

    assertEquals(
        com.ticketwar.backend.global.exception.CommonErrorCode.UNAUTHORIZED,
        exception.getErrorCode());
  }

  @Test
  void getSeats_shouldReturnMappedSeatList() {
    Long gameId = 1L;
    Game game = DomainFixtures.game(gameId);
    Seat seat = DomainFixtures.seat(10L, game, SeatStatus.AVAILABLE);
    ReflectionTestUtils.setField(seat, "section", "3루");
    ReflectionTestUtils.setField(seat, "rowLabel", "B");
    ReflectionTestUtils.setField(seat, "seatNumber", 7);
    ReflectionTestUtils.setField(seat, "grade", SeatGrade.S);
    ReflectionTestUtils.setField(seat, "price", 90000);

    when(gameRepository.findById(gameId)).thenReturn(Optional.of(game));
    when(seatRepository.findAllByGameIdOrderBySectionAscRowLabelAscSeatNumberAsc(gameId))
        .thenReturn(List.of(seat));

    var response = service.getSeats(gameId);

    assertEquals(gameId, response.gameId());
    assertEquals(1, response.seats().size());
    assertEquals(10L, response.seats().get(0).seatId());
    assertEquals("3루", response.seats().get(0).section());
    assertEquals("S", response.seats().get(0).grade());
  }

  @Test
  void getSeats_shouldThrowWhenGameNotFound() {
    when(gameRepository.findById(404L)).thenReturn(Optional.empty());

    BusinessException exception =
        assertThrows(BusinessException.class, () -> service.getSeats(404L));

    assertEquals(GameErrorCode.GAME_NOT_FOUND, exception.getErrorCode());
  }

  @Test
  void upsertSeats_shouldReturnCreatedAndUpdatedCounts() {
    Long gameId = 1L;
    Game game = DomainFixtures.game(gameId);
    Seat existingSeat = DomainFixtures.seat(11L, game, SeatStatus.AVAILABLE);
    ReflectionTestUtils.setField(existingSeat, "section", "1루");
    ReflectionTestUtils.setField(existingSeat, "rowLabel", "A");
    ReflectionTestUtils.setField(existingSeat, "seatNumber", 2);
    ReflectionTestUtils.setField(existingSeat, "grade", SeatGrade.S);
    ReflectionTestUtils.setField(existingSeat, "price", 90000);

    Seat createdSeat = DomainFixtures.seat(12L, game, SeatStatus.AVAILABLE);
    ReflectionTestUtils.setField(createdSeat, "section", "1루");
    ReflectionTestUtils.setField(createdSeat, "rowLabel", "A");
    ReflectionTestUtils.setField(createdSeat, "seatNumber", 1);
    ReflectionTestUtils.setField(createdSeat, "grade", SeatGrade.R);
    ReflectionTestUtils.setField(createdSeat, "price", 120000);

    when(gameRepository.findById(gameId)).thenReturn(Optional.of(game));
    when(seatRepository.findByGameIdAndSectionAndRowLabelAndSeatNumber(gameId, "1루", "A", 1))
        .thenReturn(Optional.empty());
    when(seatRepository.findByGameIdAndSectionAndRowLabelAndSeatNumber(gameId, "1루", "A", 2))
        .thenReturn(Optional.of(existingSeat));
    when(seatRepository.findAllByGameIdOrderBySectionAscRowLabelAscSeatNumberAsc(gameId))
        .thenReturn(List.of(createdSeat, existingSeat));
    when(seatRepository.save(any(Seat.class)))
        .thenAnswer(
            invocation -> {
              Seat saved = invocation.getArgument(0);
              ReflectionTestUtils.setField(saved, "id", 12L);
              return saved;
            });

    var response =
        service.upsertSeats(
            gameId,
            new AdminSeatBatchUpsertRequestDto(
                List.of(
                    new AdminSeatUpsertItemRequestDto(null, "1루", "A", 1, SeatGrade.R, 120000),
                    new AdminSeatUpsertItemRequestDto(null, "1루", "A", 2, SeatGrade.VIP, 180000))));

    assertEquals(1, response.createdCount());
    assertEquals(1, response.updatedCount());
    assertEquals(2, response.seats().size());
    assertEquals("VIP", response.seats().get(1).grade());
    assertEquals(180000, response.seats().get(1).price());
    verify(seatRepository).save(any(Seat.class));
  }

  @Test
  void upsertSeats_shouldUpdateExistingSeatBySeatId() {
    Long gameId = 1L;
    Game game = DomainFixtures.game(gameId);
    Seat existingSeat = DomainFixtures.seat(11L, game, SeatStatus.AVAILABLE);
    when(gameRepository.findById(gameId)).thenReturn(Optional.of(game));
    when(seatRepository.findById(11L)).thenReturn(Optional.of(existingSeat));
    when(seatRepository.findAllByGameIdOrderBySectionAscRowLabelAscSeatNumberAsc(gameId))
        .thenReturn(List.of(existingSeat));

    var response =
        service.upsertSeats(
            gameId,
            new AdminSeatBatchUpsertRequestDto(
                List.of(new AdminSeatUpsertItemRequestDto(11L, "3루", "C", 9, SeatGrade.A, 70000))));

    assertEquals(0, response.createdCount());
    assertEquals(1, response.updatedCount());
    assertEquals("3루", existingSeat.getSection());
    assertEquals(SeatGrade.A, existingSeat.getGrade());
    assertEquals(70000, existingSeat.getPrice());
  }

  @Test
  void upsertSeats_shouldThrowWhenSeatNotBelongsToGame() {
    Long gameId = 1L;
    Game game = DomainFixtures.game(gameId);
    Game anotherGame = DomainFixtures.game(2L);
    Seat seatFromAnotherGame = DomainFixtures.seat(99L, anotherGame, SeatStatus.AVAILABLE);

    when(gameRepository.findById(gameId)).thenReturn(Optional.of(game));
    when(seatRepository.findById(99L)).thenReturn(Optional.of(seatFromAnotherGame));

    BusinessException exception =
        assertThrows(
            BusinessException.class,
            () ->
                service.upsertSeats(
                    gameId,
                    new AdminSeatBatchUpsertRequestDto(
                        List.of(
                            new AdminSeatUpsertItemRequestDto(
                                99L, "1루", "A", 1, SeatGrade.R, 100000)))));

    assertEquals(GameErrorCode.SEAT_NOT_FOUND, exception.getErrorCode());
  }

  @Test
  void updateSeatPriceByGrade_shouldApplyPriceToMatchedSeats() {
    Long gameId = 1L;
    Game game = DomainFixtures.game(gameId);
    Seat seat1 = DomainFixtures.seat(1L, game, SeatStatus.AVAILABLE);
    Seat seat2 = DomainFixtures.seat(2L, game, SeatStatus.AVAILABLE);

    when(gameRepository.findById(gameId)).thenReturn(Optional.of(game));
    when(seatRepository.findAllByGameIdAndGrade(gameId, SeatGrade.R))
        .thenReturn(List.of(seat1, seat2));

    var response =
        service.updateSeatPriceByGrade(
            gameId, new AdminSeatGradePriceUpdateRequestDto(SeatGrade.R, 130000));

    assertEquals(2, response.updatedCount());
    assertEquals(130000, seat1.getPrice());
    assertEquals(130000, seat2.getPrice());
  }

  @Test
  void updateSeatPriceByGrade_shouldThrowWhenGameNotFound() {
    when(gameRepository.findById(999L)).thenReturn(Optional.empty());

    BusinessException exception =
        assertThrows(
            BusinessException.class,
            () ->
                service.updateSeatPriceByGrade(
                    999L, new AdminSeatGradePriceUpdateRequestDto(SeatGrade.R, 100000)));

    assertEquals(GameErrorCode.GAME_NOT_FOUND, exception.getErrorCode());
  }
}

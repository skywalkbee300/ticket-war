package com.ticketwar.backend.game.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.ticketwar.backend.game.dto.SeatListResponseDto;
import com.ticketwar.backend.game.dto.SeatResponseDto;
import com.ticketwar.backend.game.entity.Game;
import com.ticketwar.backend.game.entity.Seat;
import com.ticketwar.backend.game.entity.SeatStatus;
import com.ticketwar.backend.game.exception.GameErrorCode;
import com.ticketwar.backend.game.repository.GameRepository;
import com.ticketwar.backend.game.repository.SeatRepository;
import com.ticketwar.backend.global.exception.BusinessException;
import com.ticketwar.backend.pricing.entity.DiscountType;
import com.ticketwar.backend.pricing.entity.TicketType;
import com.ticketwar.backend.pricing.service.PricingPolicyService;
import com.ticketwar.backend.pricing.service.PricingQuote;
import com.ticketwar.backend.reservation.entity.Reservation;
import com.ticketwar.backend.reservation.entity.ReservationStatus;
import com.ticketwar.backend.reservation.repository.ReservationRepository;
import com.ticketwar.backend.reservation.service.ReservationPolicyService;
import com.ticketwar.backend.reservation.service.ReservationPolicySnapshot;
import com.ticketwar.backend.support.DomainFixtures;
import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class GameQueryServiceTest {

  private static final Clock FIXED_CLOCK =
      Clock.fixed(Instant.parse("2026-07-01T00:00:00Z"), ZoneOffset.UTC);

  @Mock private GameRepository gameRepository;
  @Mock private SeatRepository seatRepository;
  @Mock private ReservationRepository reservationRepository;
  @Mock private ReservationPolicyService reservationPolicyService;
  @Mock private PricingPolicyService pricingPolicyService;
  @Mock private SeasonSeatProtectionPort seasonSeats;
  @Mock private SeatOccupancyPort seatOccupancy;

  private GameQueryService gameQueryService;

  @BeforeEach
  void setUp() {
    gameQueryService =
        new GameQueryService(
            gameRepository,
            seatRepository,
            reservationRepository,
            reservationPolicyService,
            pricingPolicyService,
            FIXED_CLOCK,
            seasonSeats,
            seatOccupancy);
  }

  @Test
  void getSeats_shouldIncludeCancellationDeadlineAndHoldDetails() {
    Long gameId = 1L;
    Long userId = 7L;
    Game game = DomainFixtures.game(gameId);
    Seat seat = DomainFixtures.seat(101L, game, SeatStatus.HELD);
    OffsetDateTime holdExpiresAt = OffsetDateTime.now(FIXED_CLOCK).plusMinutes(5);
    Reservation reservation =
        DomainFixtures.reservation(
            1001L, userId, game, seat, ReservationStatus.HOLDING, holdExpiresAt);
    ReservationPolicySnapshot policy = new ReservationPolicySnapshot(2, 10080, 10, 45);

    when(gameRepository.findById(gameId)).thenReturn(Optional.of(game));
    when(reservationPolicyService.resolveForGame(game)).thenReturn(policy);
    when(reservationRepository.findActiveGameHolds(
            eq(gameId), anyList(), any(OffsetDateTime.class)))
        .thenReturn(List.of(reservation));
    when(seatRepository.findAllByGameIdOrderBySectionAscRowLabelAscSeatNumberAsc(gameId))
        .thenReturn(List.of(seat));
    when(pricingPolicyService.getActivePolicies()).thenReturn(List.of());
    when(pricingPolicyService.quoteDefaultWithPolicies(game, seat, List.of()))
        .thenReturn(
            new PricingQuote(
                120000, 20000, 100000, TicketType.ADULT, DiscountType.FIXED_AMOUNT, "주말 할인", 1L));

    SeatListResponseDto response = gameQueryService.getSeats(gameId, userId);

    assertEquals(gameId, response.gameId());
    assertEquals(45L, response.cancellationDeadlineMinutesBeforeGame());
    assertEquals("SCHEDULED", response.gameStatus());
    assertEquals(1, response.seats().size());

    SeatResponseDto seatResponse = response.seats().get(0);
    assertEquals(101L, seatResponse.seatId());
    assertEquals("HELD", seatResponse.status());
    assertEquals(100000, seatResponse.price());
    assertEquals(120000, seatResponse.basePrice());
    assertEquals(20000, seatResponse.discountAmount());
    assertEquals("ADULT", seatResponse.ticketType());
    assertEquals("주말 할인", seatResponse.pricingPolicyName());
    assertEquals(true, seatResponse.heldByMe());
    assertEquals(1001L, seatResponse.holdReservationId());
    assertEquals(holdExpiresAt, seatResponse.holdExpiresAt());
  }

  @org.junit.jupiter.params.ParameterizedTest
  @org.junit.jupiter.params.provider.CsvSource({"AVAILABLE,BOOKED", "ADMIN_HELD,ADMIN_HELD"})
  void msaOccupancyOverridesLegacySeatAndDoesNotReadLegacyReservations(
      SeatStatus legacyStatus, String expectedStatus) {
    var game = DomainFixtures.game(1L);
    var seat = DomainFixtures.seat(101L, game, legacyStatus);
    when(gameRepository.findById(1L)).thenReturn(Optional.of(game));
    when(reservationPolicyService.resolveForGame(game))
        .thenReturn(new ReservationPolicySnapshot(2, 10080, 10, 45));
    when(seatRepository.findAllByGameIdOrderBySectionAscRowLabelAscSeatNumberAsc(1L))
        .thenReturn(List.of(seat));
    when(pricingPolicyService.getActivePolicies()).thenReturn(List.of());
    when(pricingPolicyService.quoteDefaultWithPolicies(game, seat, List.of()))
        .thenReturn(
            new PricingQuote(12000, 0, 12000, TicketType.ADULT, DiscountType.NONE, null, null));
    when(seatOccupancy.find(1L, 7L))
        .thenReturn(
            Optional.of(
                java.util.Map.of(
                    101L, new SeatOccupancyPort.Occupancy(101L, "BOOKED", false, null, null))));
    assertEquals(expectedStatus, gameQueryService.getSeats(1L, 7L).seats().getFirst().status());
    verifyNoInteractions(reservationRepository);
  }

  @Test
  void getSeats_shouldThrowNotFound_whenGameDoesNotExist() {
    Long gameId = 999L;
    when(gameRepository.findById(gameId)).thenReturn(Optional.empty());

    BusinessException exception =
        assertThrows(BusinessException.class, () -> gameQueryService.getSeats(gameId, 7L));

    assertEquals(GameErrorCode.GAME_NOT_FOUND, exception.getErrorCode());
    verifyNoInteractions(
        seatRepository, reservationRepository, reservationPolicyService, pricingPolicyService);
  }
}

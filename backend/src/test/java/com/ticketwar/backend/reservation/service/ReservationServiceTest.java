package com.ticketwar.backend.reservation.service;

import static com.ticketwar.backend.support.DomainFixtures.game;
import static com.ticketwar.backend.support.DomainFixtures.reservation;
import static com.ticketwar.backend.support.DomainFixtures.seat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ticketwar.backend.game.entity.Game;
import com.ticketwar.backend.game.entity.Seat;
import com.ticketwar.backend.game.entity.SeatStatus;
import com.ticketwar.backend.game.repository.SeatRepository;
import com.ticketwar.backend.global.exception.BusinessException;
import com.ticketwar.backend.realtime.dto.SeatEventType;
import com.ticketwar.backend.realtime.dto.SeatStatusEvent;
import com.ticketwar.backend.realtime.service.SeatEventPublisher;
import com.ticketwar.backend.reservation.config.ReservationProperties;
import com.ticketwar.backend.reservation.dto.HoldSeatRequestDto;
import com.ticketwar.backend.reservation.dto.HoldSeatResponseDto;
import com.ticketwar.backend.reservation.entity.Reservation;
import com.ticketwar.backend.reservation.entity.ReservationStatus;
import com.ticketwar.backend.reservation.exception.ReservationErrorCode;
import com.ticketwar.backend.reservation.repository.ReservationRepository;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class ReservationServiceTest {

  @Mock private SeatRepository seatRepository;
  @Mock private ReservationRepository reservationRepository;
  @Mock private SeatEventPublisher seatEventPublisher;

  private ReservationService reservationService;

  @BeforeEach
  void setUp() {
    ReservationProperties reservationProperties = new ReservationProperties();
    reservationProperties.setHoldSeconds(180);
    reservationProperties.setMaxHoldPerUser(2);

    reservationService =
        new ReservationService(
            seatRepository, reservationRepository, reservationProperties, seatEventPublisher);
  }

  @Test
  void hold_shouldCreateReservation_whenSeatIsAvailable() {
    Long userId = 10L;
    Game game = game(1L);
    Seat seat = seat(101L, game, SeatStatus.AVAILABLE);
    HoldSeatRequestDto request = new HoldSeatRequestDto(game.getId(), seat.getId());

    when(seatRepository.findByIdForUpdate(seat.getId())).thenReturn(Optional.of(seat));
    when(reservationRepository.findActiveSeatHolds(anyLong(), anyList(), any()))
        .thenReturn(List.of());
    when(reservationRepository.countActiveHoldsByUserId(anyLong(), anyList(), any()))
        .thenReturn(0L);
    when(reservationRepository.save(any(Reservation.class)))
        .thenAnswer(
            invocation -> {
              Reservation saved = invocation.getArgument(0);
              org.springframework.test.util.ReflectionTestUtils.setField(saved, "id", 999L);
              return saved;
            });

    HoldSeatResponseDto response = reservationService.hold(userId, request);

    assertEquals(999L, response.reservationId());
    assertEquals("HELD", response.seatStatus());
    assertNotNull(response.holdExpiresAt());
    assertEquals(SeatStatus.HELD, seat.getStatus());
    verify(seatEventPublisher).publish(any(SeatStatusEvent.class));
  }

  @Test
  void hold_shouldThrow_whenSeatAlreadyHeldByAnotherUser() {
    Long userId = 10L;
    Game game = game(1L);
    Seat seat = seat(101L, game, SeatStatus.HELD);
    Reservation otherUsersReservation =
        reservation(
            500L, 77L, game, seat, ReservationStatus.HOLDING, OffsetDateTime.now().plusMinutes(3));

    when(seatRepository.findByIdForUpdate(seat.getId())).thenReturn(Optional.of(seat));
    when(reservationRepository.findActiveSeatHolds(anyLong(), anyList(), any()))
        .thenReturn(List.of(otherUsersReservation));

    BusinessException exception =
        assertThrows(
            BusinessException.class,
            () ->
                reservationService.hold(
                    userId, new HoldSeatRequestDto(game.getId(), seat.getId())));
    assertEquals(ReservationErrorCode.SEAT_ALREADY_HELD, exception.getErrorCode());
  }

  @Test
  void holdForPayment_shouldReuseExistingReservation_andMarkPaymentPending() {
    Long userId = 10L;
    Game game = game(1L);
    Seat seat = seat(101L, game, SeatStatus.HELD);
    Reservation existingReservation =
        reservation(
            501L,
            userId,
            game,
            seat,
            ReservationStatus.HOLDING,
            OffsetDateTime.now().plusMinutes(3));

    when(seatRepository.findByIdForUpdate(seat.getId())).thenReturn(Optional.of(seat));
    when(reservationRepository.findActiveSeatHolds(anyLong(), anyList(), any()))
        .thenReturn(List.of(existingReservation));

    Reservation result = reservationService.holdForPayment(userId, game.getId(), seat.getId());

    assertEquals(existingReservation, result);
    assertEquals(ReservationStatus.PAYMENT_PENDING, result.getStatus());
    verify(reservationRepository, never()).save(any(Reservation.class));
  }

  @Test
  void releaseHold_shouldCancelReservation_andReleaseSeat() {
    Long userId = 10L;
    Long reservationId = 700L;
    Game game = game(1L);
    Seat seat = seat(101L, game, SeatStatus.HELD);
    Reservation ownedReservation =
        reservation(
            reservationId,
            userId,
            game,
            seat,
            ReservationStatus.HOLDING,
            OffsetDateTime.now().plusMinutes(2));

    when(reservationRepository.findByIdForUpdate(reservationId))
        .thenReturn(Optional.of(ownedReservation));
    when(seatRepository.findByIdForUpdate(seat.getId())).thenReturn(Optional.of(seat));

    reservationService.releaseHold(userId, reservationId);

    assertEquals(ReservationStatus.CANCELLED, ownedReservation.getStatus());
    assertNotNull(ownedReservation.getCancelledAt());
    assertEquals(SeatStatus.AVAILABLE, seat.getStatus());
    ArgumentCaptor<SeatStatusEvent> eventCaptor = ArgumentCaptor.forClass(SeatStatusEvent.class);
    verify(seatEventPublisher).publish(eventCaptor.capture());
    assertEquals(SeatEventType.SEAT_RELEASED, eventCaptor.getValue().eventType());
  }

  @Test
  void expireHolds_shouldExpireReservations_andReleaseSeats() {
    Long userId = 10L;
    Game game = game(1L);
    Seat seat = seat(101L, game, SeatStatus.HELD);
    Reservation expiredReservation =
        reservation(
            801L,
            userId,
            game,
            seat,
            ReservationStatus.HOLDING,
            OffsetDateTime.now().minusMinutes(1));

    when(reservationRepository.findExpiredReservations(anyList(), any()))
        .thenReturn(List.of(expiredReservation));
    when(seatRepository.findByIdForUpdate(seat.getId())).thenReturn(Optional.of(seat));

    int expiredCount = reservationService.expireHolds();

    assertEquals(1, expiredCount);
    assertEquals(ReservationStatus.EXPIRED, expiredReservation.getStatus());
    assertEquals(SeatStatus.AVAILABLE, seat.getStatus());
    ArgumentCaptor<SeatStatusEvent> eventCaptor = ArgumentCaptor.forClass(SeatStatusEvent.class);
    verify(seatEventPublisher).publish(eventCaptor.capture());
    assertEquals(SeatEventType.SEAT_HOLD_EXPIRED, eventCaptor.getValue().eventType());
  }
}

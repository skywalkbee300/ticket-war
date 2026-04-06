package com.ticketwar.backend.reservation.entity;

import static com.ticketwar.backend.support.DomainFixtures.game;
import static com.ticketwar.backend.support.DomainFixtures.reservation;
import static com.ticketwar.backend.support.DomainFixtures.seat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.ticketwar.backend.game.entity.Game;
import com.ticketwar.backend.game.entity.Seat;
import com.ticketwar.backend.game.entity.SeatStatus;
import com.ticketwar.backend.global.exception.BusinessException;
import com.ticketwar.backend.reservation.exception.ReservationErrorCode;
import java.time.OffsetDateTime;
import org.junit.jupiter.api.Test;

class ReservationStateMachineTest {

  @Test
  void markPaymentPending_shouldSucceed_whenStatusIsHolding() {
    Reservation reservation = createReservation(ReservationStatus.HOLDING);
    OffsetDateTime extendedExpiry = reservation.getHoldExpiresAt().plusMinutes(2);

    reservation.markPaymentPending(extendedExpiry);

    assertEquals(ReservationStatus.PAYMENT_PENDING, reservation.getStatus());
    assertEquals(extendedExpiry, reservation.getHoldExpiresAt());
  }

  @Test
  void markPaymentPending_shouldNotShortenHoldExpiry_whenNewExpiryIsEarlier() {
    Reservation reservation = createReservation(ReservationStatus.HOLDING);
    OffsetDateTime originalExpiry = reservation.getHoldExpiresAt();
    OffsetDateTime earlierExpiry = originalExpiry.minusMinutes(1);

    reservation.markPaymentPending(earlierExpiry);

    assertEquals(ReservationStatus.PAYMENT_PENDING, reservation.getStatus());
    assertEquals(originalExpiry, reservation.getHoldExpiresAt());
  }

  @Test
  void markPaymentPending_shouldKeepHoldExpiry_whenDefaultMethodCalled() {
    Reservation reservation = createReservation(ReservationStatus.HOLDING);
    OffsetDateTime originalExpiry = reservation.getHoldExpiresAt();

    reservation.markPaymentPending();

    assertEquals(ReservationStatus.PAYMENT_PENDING, reservation.getStatus());
    assertEquals(originalExpiry, reservation.getHoldExpiresAt());
  }

  @Test
  void markPaymentPending_shouldThrow_whenStatusIsNotHolding() {
    Reservation reservation = createReservation(ReservationStatus.CONFIRMED);

    BusinessException exception =
        assertThrows(BusinessException.class, reservation::markPaymentPending);

    assertEquals(
        ReservationErrorCode.RESERVATION_INVALID_STATE_TRANSITION, exception.getErrorCode());
  }

  @Test
  void confirm_shouldSucceed_whenStatusIsPaymentPending() {
    Reservation reservation = createReservation(ReservationStatus.PAYMENT_PENDING);

    reservation.confirm();

    assertEquals(ReservationStatus.CONFIRMED, reservation.getStatus());
    assertNotNull(reservation.getConfirmedAt());
    assertNull(reservation.getHoldExpiresAt());
  }

  @Test
  void confirm_shouldThrow_whenStatusIsNotPaymentPending() {
    Reservation reservation = createReservation(ReservationStatus.HOLDING);

    BusinessException exception = assertThrows(BusinessException.class, reservation::confirm);

    assertEquals(
        ReservationErrorCode.RESERVATION_INVALID_STATE_TRANSITION, exception.getErrorCode());
  }

  @Test
  void fail_shouldSucceed_whenStatusIsPaymentPending() {
    Reservation reservation = createReservation(ReservationStatus.PAYMENT_PENDING);

    reservation.fail("payment gateway timeout");

    assertEquals(ReservationStatus.FAILED, reservation.getStatus());
    assertEquals("payment gateway timeout", reservation.getFailureReason());
    assertNull(reservation.getHoldExpiresAt());
  }

  @Test
  void fail_shouldThrow_whenStatusIsNotPaymentPending() {
    Reservation reservation = createReservation(ReservationStatus.HOLDING);

    BusinessException exception =
        assertThrows(BusinessException.class, () -> reservation.fail("x"));

    assertEquals(
        ReservationErrorCode.RESERVATION_INVALID_STATE_TRANSITION, exception.getErrorCode());
  }

  @Test
  void expire_shouldSucceed_whenStatusIsHolding() {
    Reservation reservation = createReservation(ReservationStatus.HOLDING);

    reservation.expire();

    assertEquals(ReservationStatus.EXPIRED, reservation.getStatus());
    assertNull(reservation.getHoldExpiresAt());
  }

  @Test
  void expire_shouldThrow_whenStatusIsConfirmed() {
    Reservation reservation = createReservation(ReservationStatus.CONFIRMED);

    BusinessException exception = assertThrows(BusinessException.class, reservation::expire);

    assertEquals(
        ReservationErrorCode.RESERVATION_INVALID_STATE_TRANSITION, exception.getErrorCode());
  }

  @Test
  void cancel_shouldSucceed_whenStatusIsPaymentPending() {
    Reservation reservation = createReservation(ReservationStatus.PAYMENT_PENDING);

    reservation.cancel();

    assertEquals(ReservationStatus.CANCELLED, reservation.getStatus());
    assertNotNull(reservation.getCancelledAt());
    assertNull(reservation.getHoldExpiresAt());
  }

  @Test
  void cancel_shouldSucceed_whenStatusIsConfirmed() {
    Reservation reservation = createReservation(ReservationStatus.CONFIRMED);

    reservation.cancel();

    assertEquals(ReservationStatus.CANCELLED, reservation.getStatus());
    assertNotNull(reservation.getCancelledAt());
    assertNull(reservation.getHoldExpiresAt());
  }

  @Test
  void cancel_shouldThrow_whenStatusIsFailed() {
    Reservation reservation = createReservation(ReservationStatus.FAILED);

    BusinessException exception = assertThrows(BusinessException.class, reservation::cancel);

    assertEquals(
        ReservationErrorCode.RESERVATION_INVALID_STATE_TRANSITION, exception.getErrorCode());
  }

  private Reservation createReservation(ReservationStatus status) {
    Game game = game(1L);
    Seat seat = seat(10L, game, SeatStatus.HELD);
    return reservation(100L, 1L, game, seat, status, OffsetDateTime.now().plusMinutes(3));
  }
}

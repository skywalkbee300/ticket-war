package com.ticketwar.backend.integration.payment;

import static com.ticketwar.backend.support.DomainFixtures.game;
import static com.ticketwar.backend.support.DomainFixtures.payment;
import static com.ticketwar.backend.support.DomainFixtures.reservation;
import static com.ticketwar.backend.support.DomainFixtures.seat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.ticketwar.backend.game.entity.Game;
import com.ticketwar.backend.game.entity.Seat;
import com.ticketwar.backend.game.entity.SeatStatus;
import com.ticketwar.backend.payment.entity.Payment;
import com.ticketwar.backend.payment.entity.PaymentStatus;
import com.ticketwar.backend.reservation.entity.Reservation;
import com.ticketwar.backend.reservation.entity.ReservationStatus;
import java.time.OffsetDateTime;
import org.junit.jupiter.api.Test;

class ReservationPaymentAdapterTest {

  private final ReservationPaymentAdapter adapter = new ReservationPaymentAdapter();

  @Test
  void confirmForPaymentSuccess_shouldConfirmReservationAndBookSeat() {
    Payment payment =
        paymentFixture(ReservationStatus.PAYMENT_PENDING, SeatStatus.HELD, PaymentStatus.SUCCESS);

    PaymentReservationTransitionResult result = adapter.confirmForPaymentSuccess(payment);

    assertEquals("CONFIRMED", result.reservationStatus());
    assertEquals("BOOKED", result.seatStatus());
    assertEquals(ReservationStatus.CONFIRMED, payment.getReservation().getStatus());
    assertEquals(SeatStatus.BOOKED, payment.getReservation().getSeat().getStatus());
  }

  @Test
  void confirmForPaymentSuccess_shouldBeIdempotent_whenReservationAlreadyConfirmed() {
    Payment payment =
        paymentFixture(ReservationStatus.CONFIRMED, SeatStatus.BOOKED, PaymentStatus.SUCCESS);

    PaymentReservationTransitionResult result = adapter.confirmForPaymentSuccess(payment);

    assertEquals("CONFIRMED", result.reservationStatus());
    assertEquals("BOOKED", result.seatStatus());
    assertEquals(ReservationStatus.CONFIRMED, payment.getReservation().getStatus());
    assertEquals(SeatStatus.BOOKED, payment.getReservation().getSeat().getStatus());
  }

  @Test
  void failForPaymentFailure_shouldFailReservationAndReleaseHeldSeat() {
    Payment payment =
        paymentFixture(ReservationStatus.PAYMENT_PENDING, SeatStatus.HELD, PaymentStatus.FAILED);

    PaymentReservationTransitionResult result = adapter.failForPaymentFailure(payment);

    assertEquals("FAILED", result.reservationStatus());
    assertEquals("AVAILABLE", result.seatStatus());
    assertEquals(ReservationStatus.FAILED, payment.getReservation().getStatus());
    assertEquals(SeatStatus.AVAILABLE, payment.getReservation().getSeat().getStatus());
  }

  @Test
  void failForPaymentFailure_shouldBeIdempotent_whenReservationAlreadyFailed() {
    Payment payment =
        paymentFixture(ReservationStatus.FAILED, SeatStatus.AVAILABLE, PaymentStatus.FAILED);

    PaymentReservationTransitionResult result = adapter.failForPaymentFailure(payment);

    assertEquals("FAILED", result.reservationStatus());
    assertEquals("AVAILABLE", result.seatStatus());
    assertEquals(ReservationStatus.FAILED, payment.getReservation().getStatus());
    assertEquals(SeatStatus.AVAILABLE, payment.getReservation().getSeat().getStatus());
  }

  @Test
  void cancelForPaymentCancellation_shouldCancelReservationAndReleaseBookedSeat() {
    Payment payment =
        paymentFixture(ReservationStatus.CONFIRMED, SeatStatus.BOOKED, PaymentStatus.CANCELLED);

    PaymentReservationTransitionResult result = adapter.cancelForPaymentCancellation(payment);

    assertEquals("CANCELLED", result.reservationStatus());
    assertEquals("AVAILABLE", result.seatStatus());
    assertEquals(ReservationStatus.CANCELLED, payment.getReservation().getStatus());
    assertEquals(SeatStatus.AVAILABLE, payment.getReservation().getSeat().getStatus());
  }

  @Test
  void cancelForPaymentCancellation_shouldBeIdempotent_whenReservationAlreadyCancelled() {
    Payment payment =
        paymentFixture(ReservationStatus.CANCELLED, SeatStatus.AVAILABLE, PaymentStatus.CANCELLED);

    PaymentReservationTransitionResult result = adapter.cancelForPaymentCancellation(payment);

    assertEquals("CANCELLED", result.reservationStatus());
    assertEquals("AVAILABLE", result.seatStatus());
    assertEquals(ReservationStatus.CANCELLED, payment.getReservation().getStatus());
    assertEquals(SeatStatus.AVAILABLE, payment.getReservation().getSeat().getStatus());
  }

  @Test
  void expireForPaymentHoldExpired_shouldExpireReservationAndReleaseHeldSeat() {
    Payment payment =
        paymentFixture(ReservationStatus.PAYMENT_PENDING, SeatStatus.HELD, PaymentStatus.CANCELLED);

    PaymentReservationTransitionResult result = adapter.expireForPaymentHoldExpired(payment);

    assertEquals("EXPIRED", result.reservationStatus());
    assertEquals("AVAILABLE", result.seatStatus());
    assertEquals(ReservationStatus.EXPIRED, payment.getReservation().getStatus());
    assertEquals(SeatStatus.AVAILABLE, payment.getReservation().getSeat().getStatus());
  }

  @Test
  void statePredicates_shouldReflectReservationAndSeatState() {
    Payment payment =
        paymentFixture(ReservationStatus.PAYMENT_PENDING, SeatStatus.HELD, PaymentStatus.READY);

    assertTrue(adapter.isSeatHeldForPayment(payment));
    assertFalse(adapter.isHoldExpired(payment, OffsetDateTime.now().minusMinutes(1)));
    assertTrue(adapter.isHoldExpired(payment, OffsetDateTime.now().plusHours(1)));
  }

  private Payment paymentFixture(
      ReservationStatus reservationStatus, SeatStatus seatStatus, PaymentStatus paymentStatus) {
    Game game = game(1L);
    Seat seat = seat(101L, game, seatStatus);
    Reservation reservation =
        reservation(201L, 10L, game, seat, reservationStatus, OffsetDateTime.now().plusMinutes(5));
    return payment(301L, reservation, "pay_1", "idem_1", 120000, paymentStatus);
  }
}

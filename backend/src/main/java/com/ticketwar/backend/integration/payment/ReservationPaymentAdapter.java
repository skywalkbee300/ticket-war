package com.ticketwar.backend.integration.payment;

import com.ticketwar.backend.game.entity.Seat;
import com.ticketwar.backend.game.entity.SeatStatus;
import com.ticketwar.backend.payment.entity.Payment;
import com.ticketwar.backend.reservation.entity.Reservation;
import com.ticketwar.backend.reservation.entity.ReservationStatus;
import java.time.OffsetDateTime;
import org.springframework.stereotype.Component;

@Component
public class ReservationPaymentAdapter implements ReservationPaymentPort {

  @Override
  public PaymentReservationTransitionResult confirmForPaymentSuccess(Payment payment) {
    Reservation reservation = payment.getReservation();
    Seat seat = reservation.getSeat();
    if (reservation.getStatus() != ReservationStatus.CONFIRMED) {
      reservation.confirm();
    }
    seat.markBooked();
    return snapshot(payment);
  }

  @Override
  public PaymentReservationTransitionResult expireForPaymentHoldExpired(Payment payment) {
    Reservation reservation = payment.getReservation();
    Seat seat = reservation.getSeat();
    if (seat.getStatus() == SeatStatus.HELD) {
      seat.markAvailable();
    }
    reservation.expire();
    return snapshot(payment);
  }

  @Override
  public PaymentReservationTransitionResult failForPaymentFailure(Payment payment) {
    Reservation reservation = payment.getReservation();
    Seat seat = reservation.getSeat();
    if (reservation.getStatus() != ReservationStatus.FAILED) {
      reservation.fail(payment.getFailReason());
    }
    if (seat.getStatus() == SeatStatus.HELD) {
      seat.markAvailable();
    }
    return snapshot(payment);
  }

  @Override
  public PaymentReservationTransitionResult cancelForPaymentCancellation(Payment payment) {
    Reservation reservation = payment.getReservation();
    Seat seat = reservation.getSeat();
    if (reservation.getStatus() != ReservationStatus.CANCELLED) {
      reservation.cancel();
    }
    if (seat.getStatus() == SeatStatus.HELD || seat.getStatus() == SeatStatus.BOOKED) {
      seat.markAvailable();
    }
    return snapshot(payment);
  }

  @Override
  public boolean isHoldExpired(Payment payment, OffsetDateTime now) {
    return payment.getReservation().isExpired(now);
  }

  @Override
  public boolean isSeatHeldForPayment(Payment payment) {
    return payment.getReservation().getSeat().getStatus() == SeatStatus.HELD;
  }

  @Override
  public PaymentReservationTransitionResult snapshot(Payment payment) {
    Reservation reservation = payment.getReservation();
    Seat seat = reservation.getSeat();
    return new PaymentReservationTransitionResult(
        reservation.getGame().getId(),
        reservation.getId(),
        seat.getId(),
        seat.getStatus().name(),
        reservation.getStatus().name(),
        reservation.getUserId(),
        reservation.getHoldExpiresAt());
  }
}

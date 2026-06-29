package com.ticketwar.backend.booking.entity;

import static com.ticketwar.backend.support.DomainFixtures.game;
import static com.ticketwar.backend.support.DomainFixtures.seat;
import static org.junit.jupiter.api.Assertions.assertEquals;

import com.ticketwar.backend.game.entity.Game;
import com.ticketwar.backend.game.entity.Seat;
import com.ticketwar.backend.game.entity.SeatStatus;
import com.ticketwar.backend.payment.entity.Payment;
import com.ticketwar.backend.reservation.entity.Reservation;
import com.ticketwar.backend.reservation.entity.ReservationStatus;
import com.ticketwar.backend.ticket.entity.Ticket;
import java.time.OffsetDateTime;
import org.junit.jupiter.api.Test;

class BookingPolicyFoundationTest {

  @Test
  void reservation_shouldDefaultToOnlineChannelAndCaptureSeatPrice() {
    Game game = game(1L);
    Seat seat = seat(101L, game, SeatStatus.HELD);

    Reservation reservation =
        new Reservation(
            10L, game, seat, ReservationStatus.HOLDING, OffsetDateTime.now().plusMinutes(5));

    assertEquals(BookingChannel.ONLINE, reservation.getBookingChannel());
    assertEquals(seat.getPrice(), reservation.getPriceSnapshot());
  }

  @Test
  void reservation_shouldAllowExplicitBookingChannelAudienceTypeAndPriceSnapshot() {
    Game game = game(1L);
    Seat seat = seat(101L, game, SeatStatus.HELD);

    Reservation reservation =
        new Reservation(
            10L,
            game,
            seat,
            ReservationStatus.HOLDING,
            OffsetDateTime.now().plusMinutes(5),
            BookingChannel.GROUP_BOOKING,
            BookingAudienceType.GROUP_BOOKING_MANAGER,
            75000);

    assertEquals(BookingChannel.GROUP_BOOKING, reservation.getBookingChannel());
    assertEquals(BookingAudienceType.GROUP_BOOKING_MANAGER, reservation.getBookingAudienceType());
    assertEquals(75000, reservation.getPriceSnapshot());
  }

  @Test
  void paymentAndTicket_shouldInheritBookingPolicySnapshotFromReservation() {
    Game game = game(1L);
    Seat seat = seat(101L, game, SeatStatus.HELD);
    Reservation reservation =
        new Reservation(
            10L,
            game,
            seat,
            ReservationStatus.PAYMENT_PENDING,
            OffsetDateTime.now().plusMinutes(5),
            BookingChannel.SEASON_TICKET,
            BookingAudienceType.SEASON_TICKET_HOLDER,
            0);

    Payment payment = new Payment(reservation, "pay_1", "idem_1", 0);
    Ticket ticket = new Ticket(reservation, payment, "TICKET-1", "nonce-1");

    assertEquals(BookingChannel.SEASON_TICKET, payment.getBookingChannel());
    assertEquals(BookingAudienceType.SEASON_TICKET_HOLDER, payment.getBookingAudienceType());
    assertEquals(BookingChannel.SEASON_TICKET, ticket.getBookingChannel());
    assertEquals(BookingAudienceType.SEASON_TICKET_HOLDER, ticket.getBookingAudienceType());
  }
}

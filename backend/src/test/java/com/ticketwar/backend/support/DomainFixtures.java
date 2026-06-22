package com.ticketwar.backend.support;

import com.ticketwar.backend.game.entity.Game;
import com.ticketwar.backend.game.entity.GameStatus;
import com.ticketwar.backend.game.entity.Seat;
import com.ticketwar.backend.game.entity.SeatGrade;
import com.ticketwar.backend.game.entity.SeatStatus;
import com.ticketwar.backend.global.security.Role;
import com.ticketwar.backend.payment.entity.Payment;
import com.ticketwar.backend.payment.entity.PaymentStatus;
import com.ticketwar.backend.reservation.entity.Reservation;
import com.ticketwar.backend.reservation.entity.ReservationStatus;
import com.ticketwar.backend.ticket.entity.Ticket;
import com.ticketwar.backend.ticket.entity.TicketStatus;
import com.ticketwar.backend.user.entity.User;
import java.lang.reflect.Constructor;
import java.time.OffsetDateTime;
import org.springframework.test.util.ReflectionTestUtils;

public final class DomainFixtures {

  private DomainFixtures() {}

  public static Game game(Long id) {
    Game game = instantiate(Game.class);
    ReflectionTestUtils.setField(game, "id", id);
    ReflectionTestUtils.setField(game, "homeTeam", "Home");
    ReflectionTestUtils.setField(game, "awayTeam", "Away");
    ReflectionTestUtils.setField(game, "stadiumName", "Stadium");
    ReflectionTestUtils.setField(game, "startsAt", OffsetDateTime.now().plusHours(2));
    ReflectionTestUtils.setField(game, "status", GameStatus.SCHEDULED);
    return game;
  }

  public static Seat seat(Long id, Game game, SeatStatus status) {
    Seat seat = instantiate(Seat.class);
    ReflectionTestUtils.setField(seat, "id", id);
    ReflectionTestUtils.setField(seat, "game", game);
    ReflectionTestUtils.setField(seat, "section", "A");
    ReflectionTestUtils.setField(seat, "rowLabel", "1");
    ReflectionTestUtils.setField(seat, "seatNumber", 1);
    ReflectionTestUtils.setField(seat, "grade", SeatGrade.R);
    ReflectionTestUtils.setField(seat, "price", 100000);
    ReflectionTestUtils.setField(seat, "status", status);
    ReflectionTestUtils.setField(seat, "version", 0L);
    return seat;
  }

  public static Reservation reservation(
      Long id,
      Long userId,
      Game game,
      Seat seat,
      ReservationStatus status,
      OffsetDateTime holdExpiresAt) {
    Reservation reservation = new Reservation(userId, game, seat, status, holdExpiresAt);
    ReflectionTestUtils.setField(reservation, "id", id);
    return reservation;
  }

  public static Payment payment(
      Long id,
      Reservation reservation,
      String paymentRequestId,
      String idempotencyKey,
      Integer amount,
      PaymentStatus status) {
    Payment payment = new Payment(reservation, paymentRequestId, idempotencyKey, amount);
    ReflectionTestUtils.setField(payment, "id", id);
    ReflectionTestUtils.setField(payment, "status", status);
    return payment;
  }

  public static User user(Long id, String email, String password, Role role) {
    User user = new User(email, password, role);
    ReflectionTestUtils.setField(user, "id", id);
    return user;
  }

  public static Ticket ticket(
      Long id,
      Reservation reservation,
      Payment payment,
      String ticketNumber,
      String qrNonce,
      TicketStatus status) {
    Ticket ticket = new Ticket(reservation, payment, ticketNumber, qrNonce);
    ReflectionTestUtils.setField(ticket, "id", id);
    ReflectionTestUtils.setField(ticket, "status", status);
    return ticket;
  }

  private static <T> T instantiate(Class<T> type) {
    try {
      Constructor<T> constructor = type.getDeclaredConstructor();
      constructor.setAccessible(true);
      return constructor.newInstance();
    } catch (Exception exception) {
      throw new IllegalStateException("Failed to instantiate " + type.getSimpleName(), exception);
    }
  }
}

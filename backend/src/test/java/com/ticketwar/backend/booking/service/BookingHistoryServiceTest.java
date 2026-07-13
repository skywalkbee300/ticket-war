package com.ticketwar.backend.booking.service;

import static com.ticketwar.backend.support.DomainFixtures.game;
import static com.ticketwar.backend.support.DomainFixtures.payment;
import static com.ticketwar.backend.support.DomainFixtures.reservation;
import static com.ticketwar.backend.support.DomainFixtures.seat;
import static com.ticketwar.backend.support.DomainFixtures.ticket;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.when;

import com.ticketwar.backend.booking.dto.BookingHistoryListResponseDto;
import com.ticketwar.backend.booking.entity.BookingAudienceType;
import com.ticketwar.backend.booking.entity.BookingChannel;
import com.ticketwar.backend.game.entity.Game;
import com.ticketwar.backend.game.entity.Seat;
import com.ticketwar.backend.game.entity.SeatStatus;
import com.ticketwar.backend.global.exception.BusinessException;
import com.ticketwar.backend.global.exception.CommonErrorCode;
import com.ticketwar.backend.payment.entity.Payment;
import com.ticketwar.backend.payment.entity.PaymentStatus;
import com.ticketwar.backend.payment.repository.PaymentRepository;
import com.ticketwar.backend.reservation.entity.Reservation;
import com.ticketwar.backend.reservation.entity.ReservationStatus;
import com.ticketwar.backend.reservation.repository.ReservationRepository;
import com.ticketwar.backend.reservation.service.ReservationPolicyService;
import com.ticketwar.backend.reservation.service.ReservationPolicySnapshot;
import com.ticketwar.backend.ticket.entity.Ticket;
import com.ticketwar.backend.ticket.entity.TicketStatus;
import com.ticketwar.backend.ticket.service.TicketHistoryProjection;
import com.ticketwar.backend.ticket.service.TicketHistoryProjectionPort;
import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class BookingHistoryServiceTest {

  private static final Clock FIXED_CLOCK =
      Clock.fixed(Instant.parse("2026-07-01T00:00:00Z"), ZoneOffset.UTC);
  private static final OffsetDateTime NOW = OffsetDateTime.now(FIXED_CLOCK);

  @Mock private ReservationRepository reservationRepository;
  @Mock private PaymentRepository paymentRepository;
  @Mock private TicketHistoryProjectionPort ticketHistoryProjectionPort;
  @Mock private ReservationPolicyService reservationPolicyService;

  private BookingHistoryService bookingHistoryService;

  @BeforeEach
  void setUp() {
    bookingHistoryService =
        new BookingHistoryService(
            reservationRepository,
            paymentRepository,
            ticketHistoryProjectionPort,
            reservationPolicyService,
            FIXED_CLOCK);
  }

  @Test
  void getMyBookingHistory_shouldReturnConfirmedBookingWithRefundableFlag() {
    Long userId = 10L;
    Game game = game(1L);
    ReflectionTestUtils.setField(game, "startsAt", NOW.plusHours(3));
    Seat seat = seat(101L, game, SeatStatus.BOOKED);
    Reservation reservation =
        reservation(1001L, userId, game, seat, ReservationStatus.CONFIRMED, NOW.plusMinutes(5));
    Payment payment = payment(2001L, reservation, "pay_1", "idem_1", 120000, PaymentStatus.SUCCESS);
    ReflectionTestUtils.setField(
        payment, "respondedAt", OffsetDateTime.parse("2026-05-10T18:12:00+09:00"));
    Ticket ticket = ticket(3001L, reservation, payment, "tk_1", "nonce_1", TicketStatus.ISSUED);

    when(reservationRepository.findHistoryByUserId(userId)).thenReturn(List.of(reservation));
    when(paymentRepository.findHistoryByReservationIds(List.of(1001L)))
        .thenReturn(List.of(payment));
    when(ticketHistoryProjectionPort.findByReservationIds(List.of(1001L)))
        .thenReturn(List.of(projection(ticket)));
    when(reservationPolicyService.resolveForGame(game))
        .thenReturn(new ReservationPolicySnapshot(2, 10080, 10, 30));

    BookingHistoryListResponseDto response =
        bookingHistoryService.getMyBookingHistory(userId, "CONFIRMED");

    assertEquals(1, response.bookings().size());
    assertEquals("CONFIRMED", response.bookings().get(0).bookingStatus());
    assertEquals("pay_1", response.bookings().get(0).paymentRequestId());
    assertEquals("tk_1", response.bookings().get(0).ticketNumber());
    assertEquals(true, response.bookings().get(0).refundable());
  }

  @Test
  void getMyBookingHistory_shouldFilterRefundedBooking() {
    Long userId = 10L;
    Game game = game(1L);
    Seat seat = seat(101L, game, SeatStatus.AVAILABLE);
    Reservation reservation =
        reservation(1001L, userId, game, seat, ReservationStatus.CANCELLED, NOW.plusMinutes(5));
    Payment payment =
        payment(2001L, reservation, "pay_1", "idem_1", 120000, PaymentStatus.CANCELLED);
    Ticket ticket = ticket(3001L, reservation, payment, "tk_1", "nonce_1", TicketStatus.ISSUED);
    ticket.markCancelled();

    when(reservationRepository.findHistoryByUserId(userId)).thenReturn(List.of(reservation));
    when(paymentRepository.findHistoryByReservationIds(List.of(1001L)))
        .thenReturn(List.of(payment));
    when(ticketHistoryProjectionPort.findByReservationIds(List.of(1001L)))
        .thenReturn(List.of(projection(ticket)));

    BookingHistoryListResponseDto response =
        bookingHistoryService.getMyBookingHistory(userId, "REFUNDED");

    assertEquals(1, response.bookings().size());
    assertEquals("REFUNDED", response.bookings().get(0).bookingStatus());
    assertEquals(false, response.bookings().get(0).refundable());
  }

  @Test
  void getMyBookingHistory_shouldReturnSeasonTicketDisplayTextInsteadOfZeroAmountCopy() {
    Long userId = 10L;
    Game game = game(1L);
    ReflectionTestUtils.setField(game, "startsAt", NOW.plusHours(3));
    Seat seat = seat(101L, game, SeatStatus.BOOKED);
    Reservation reservation =
        new Reservation(
            userId,
            game,
            seat,
            ReservationStatus.PAYMENT_PENDING,
            null,
            BookingChannel.SEASON_TICKET,
            BookingAudienceType.SEASON_TICKET_HOLDER,
            120000);
    ReflectionTestUtils.setField(reservation, "id", 1002L);
    reservation.confirm();
    Payment payment =
        payment(2002L, reservation, "pay_season", "idem_season", 0, PaymentStatus.SUCCESS);
    Ticket ticket =
        ticket(3002L, reservation, payment, "tk_season", "nonce_season", TicketStatus.ISSUED);

    when(reservationRepository.findHistoryByUserId(userId)).thenReturn(List.of(reservation));
    when(paymentRepository.findHistoryByReservationIds(List.of(1002L)))
        .thenReturn(List.of(payment));
    when(ticketHistoryProjectionPort.findByReservationIds(List.of(1002L)))
        .thenReturn(List.of(projection(ticket)));
    when(reservationPolicyService.resolveForGame(game))
        .thenReturn(new ReservationPolicySnapshot(2, 10080, 10, 30));

    BookingHistoryListResponseDto response =
        bookingHistoryService.getMyBookingHistory(userId, "CONFIRMED");

    assertEquals(1, response.bookings().size());
    assertEquals("SEASON_TICKET", response.bookings().get(0).bookingChannel());
    assertEquals("시즌권", response.bookings().get(0).bookingChannelLabel());
    assertEquals("시즌권 혜택으로 발급된 티켓입니다.", response.bookings().get(0).bookingChannelGuide());
    assertEquals("시즌권 발급", response.bookings().get(0).paymentDisplayText());
  }

  @Test
  void getMyBookingHistory_shouldThrowWhenUserIdMissing() {
    BusinessException exception =
        assertThrows(
            BusinessException.class, () -> bookingHistoryService.getMyBookingHistory(null, null));

    assertEquals(CommonErrorCode.UNAUTHORIZED, exception.getErrorCode());
  }

  private TicketHistoryProjection projection(Ticket ticket) {
    return new TicketHistoryProjection(
        ticket.getReservation().getId(),
        ticket.getTicketNumber(),
        ticket.getStatus().name(),
        ticket.getIssuedAt(),
        ticket.getCheckedInAt(),
        ticket.getCancelledAt());
  }
}

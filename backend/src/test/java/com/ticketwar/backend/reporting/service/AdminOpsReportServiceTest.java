package com.ticketwar.backend.reporting.service;

import static com.ticketwar.backend.support.DomainFixtures.game;
import static com.ticketwar.backend.support.DomainFixtures.payment;
import static com.ticketwar.backend.support.DomainFixtures.reservation;
import static com.ticketwar.backend.support.DomainFixtures.seat;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

import com.ticketwar.backend.booking.entity.BookingChannel;
import com.ticketwar.backend.game.entity.Game;
import com.ticketwar.backend.game.entity.GameStatus;
import com.ticketwar.backend.game.entity.Seat;
import com.ticketwar.backend.game.entity.SeatGrade;
import com.ticketwar.backend.game.entity.SeatStatus;
import com.ticketwar.backend.game.repository.GameRepository;
import com.ticketwar.backend.game.repository.SeatRepository;
import com.ticketwar.backend.payment.entity.Payment;
import com.ticketwar.backend.payment.entity.PaymentStatus;
import com.ticketwar.backend.payment.repository.PaymentRepository;
import com.ticketwar.backend.reporting.repository.GameSettlementRepository;
import com.ticketwar.backend.reservation.entity.Reservation;
import com.ticketwar.backend.reservation.entity.ReservationStatus;
import java.time.OffsetDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class AdminOpsReportServiceTest {

  @Mock private GameRepository gameRepository;
  @Mock private SeatRepository seatRepository;
  @Mock private PaymentRepository paymentRepository;
  @Mock private GameSettlementRepository gameSettlementRepository;

  @InjectMocks private AdminOpsReportService adminOpsReportService;

  @Test
  void getReport_shouldAggregateRevenueRefundChannelAndSeatGrade() {
    OffsetDateTime from = OffsetDateTime.parse("2026-06-01T00:00:00+09:00");
    OffsetDateTime to = OffsetDateTime.parse("2026-06-30T23:59:59+09:00");
    Game game = game(1L);
    ReflectionTestUtils.setField(
        game, "startsAt", OffsetDateTime.parse("2026-06-15T18:30:00+09:00"));

    Seat soldSeat = seat(101L, game, SeatStatus.BOOKED);
    Seat cancelledSeat = seat(102L, game, SeatStatus.AVAILABLE);
    Seat unsoldSeat = seat(103L, game, SeatStatus.AVAILABLE);
    ReflectionTestUtils.setField(cancelledSeat, "grade", SeatGrade.S);
    ReflectionTestUtils.setField(cancelledSeat, "price", 80000);

    Payment success =
        reportPayment(
            201L, 301L, 10L, game, soldSeat, BookingChannel.ONLINE, 100000, PaymentStatus.SUCCESS);
    Payment cancelled =
        reportPayment(
            202L,
            302L,
            11L,
            game,
            cancelledSeat,
            BookingChannel.BOX_OFFICE,
            80000,
            PaymentStatus.CANCELLED);

    when(gameRepository.findOpsReportGames(from, to, GameStatus.SCHEDULED))
        .thenReturn(List.of(game));
    when(seatRepository.findAllByGameIds(List.of(1L)))
        .thenReturn(List.of(soldSeat, cancelledSeat, unsoldSeat));
    when(paymentRepository.findOpsReportPayments(eq(List.of(1L)), any()))
        .thenReturn(List.of(success, cancelled));
    when(gameSettlementRepository.findAllByGameIds(List.of(1L))).thenReturn(List.of());

    var response = adminOpsReportService.getReport(from, to, GameStatus.SCHEDULED);

    assertThat(response.totals().gameCount()).isEqualTo(1);
    assertThat(response.totals().soldTicketCount()).isEqualTo(1);
    assertThat(response.totals().cancelledTicketCount()).isEqualTo(1);
    assertThat(response.totals().grossRevenue()).isEqualTo(180000);
    assertThat(response.totals().refundAmount()).isEqualTo(80000);
    assertThat(response.totals().netRevenue()).isEqualTo(100000);

    var gameReport = response.games().getFirst();
    assertThat(gameReport.totalSeatCount()).isEqualTo(3);
    assertThat(gameReport.settlementStatus()).isEqualTo("OPEN");
    assertThat(gameReport.settlementValidationStatus()).isEqualTo("WARNING");
    assertThat(gameReport.channelReports())
        .extracting("channel", "grossRevenue", "refundAmount", "netRevenue")
        .containsExactly(
            org.assertj.core.groups.Tuple.tuple(BookingChannel.ONLINE, 100000L, 0L, 100000L),
            org.assertj.core.groups.Tuple.tuple(BookingChannel.BOX_OFFICE, 80000L, 80000L, 0L));
    assertThat(gameReport.seatGradeReports())
        .extracting("grade", "totalSeatCount", "soldSeatCount", "salesRate")
        .contains(
            org.assertj.core.groups.Tuple.tuple(SeatGrade.R, 2L, 1L, 50.0),
            org.assertj.core.groups.Tuple.tuple(SeatGrade.S, 1L, 0L, 0.0));
  }

  @Test
  void getReport_shouldReturnEmptyReportWhenNoGameMatches() {
    when(gameRepository.findOpsReportGames(null, null, null)).thenReturn(List.of());

    var response = adminOpsReportService.getReport(null, null, null);

    assertThat(response.games()).isEmpty();
    assertThat(response.totals().gameCount()).isZero();
    assertThat(response.totals().netRevenue()).isZero();
  }

  private Payment reportPayment(
      Long paymentId,
      Long reservationId,
      Long userId,
      Game game,
      Seat seat,
      BookingChannel channel,
      int amount,
      PaymentStatus status) {
    Reservation reservation =
        reservation(reservationId, userId, game, seat, ReservationStatus.CONFIRMED, null);
    ReflectionTestUtils.setField(reservation, "bookingChannel", channel);
    Payment payment =
        payment(paymentId, reservation, "pay_" + paymentId, "idem_" + paymentId, amount, status);
    ReflectionTestUtils.setField(payment, "bookingChannel", channel);
    return payment;
  }
}

package com.ticketwar.backend.reporting.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ticketwar.backend.booking.entity.BookingChannel;
import com.ticketwar.backend.game.entity.GameStatus;
import com.ticketwar.backend.game.entity.SeatGrade;
import com.ticketwar.backend.integration.reporting.ReportingReadPort;
import com.ticketwar.backend.integration.reporting.projection.ReportingDashboardFailureSnapshot;
import com.ticketwar.backend.integration.reporting.projection.ReportingDashboardGameSnapshot;
import com.ticketwar.backend.integration.reporting.projection.ReportingGameSnapshot;
import com.ticketwar.backend.integration.reporting.projection.ReportingPaymentMethodType;
import com.ticketwar.backend.integration.reporting.projection.ReportingPaymentSnapshot;
import com.ticketwar.backend.integration.reporting.projection.ReportingPaymentStatus;
import com.ticketwar.backend.integration.reporting.projection.ReportingSeatSnapshot;
import com.ticketwar.backend.traffic.service.QueueTokenService;
import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class AdminOpsReportServiceTest {

  @Mock private ReportingReadPort reportingReadPort;
  @Mock private QueueTokenService queueTokenService;
  @Mock private Clock clock;

  @InjectMocks private AdminOpsReportService adminOpsReportService;

  @Test
  void getReport_shouldAggregateRevenueRefundChannelAndSeatGrade() {
    OffsetDateTime from = OffsetDateTime.parse("2026-06-01T00:00:00+09:00");
    OffsetDateTime to = OffsetDateTime.parse("2026-06-30T23:59:59+09:00");
    ReportingGameSnapshot game = gameSnapshot(1L);
    ReportingPaymentSnapshot success =
        paymentSnapshot(
            "pay_1", ReportingPaymentStatus.SUCCESS, BookingChannel.ONLINE, 100000, SeatGrade.R);
    ReportingPaymentSnapshot cancelled =
        paymentSnapshot(
            "pay_2",
            ReportingPaymentStatus.CANCELLED,
            BookingChannel.BOX_OFFICE,
            80000,
            SeatGrade.S);

    when(reportingReadPort.findOpsReportGames(from, to, GameStatus.SCHEDULED))
        .thenReturn(List.of(game));
    when(reportingReadPort.findSeatsByGameIds(List.of(1L)))
        .thenReturn(
            List.of(
                new ReportingSeatSnapshot(1L, SeatGrade.R),
                new ReportingSeatSnapshot(1L, SeatGrade.S),
                new ReportingSeatSnapshot(1L, SeatGrade.R)));
    when(reportingReadPort.findOpsReportPayments(List.of(1L)))
        .thenReturn(List.of(success, cancelled));
    when(reportingReadPort.findSettlementsByGameIds(List.of(1L))).thenReturn(List.of());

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
    when(reportingReadPort.findOpsReportGames(null, null, null)).thenReturn(List.of());

    var response = adminOpsReportService.getReport(null, null, null);

    assertThat(response.games()).isEmpty();
    assertThat(response.totals().gameCount()).isZero();
    assertThat(response.totals().netRevenue()).isZero();
  }

  @Test
  void getDashboard_shouldSummarizeTodayMoneyFailuresAndOpenStatus() {
    Clock fixedClock = Clock.fixed(Instant.parse("2026-06-15T06:00:00Z"), ZoneId.of("Asia/Seoul"));
    when(clock.instant()).thenReturn(fixedClock.instant());
    when(clock.getZone()).thenReturn(fixedClock.getZone());
    ReportingDashboardGameSnapshot game = dashboardGameSnapshot(1L);
    ReportingPaymentSnapshot success =
        paymentSnapshot(
            "pay_1", ReportingPaymentStatus.SUCCESS, BookingChannel.ONLINE, 100000, SeatGrade.R);
    ReportingPaymentSnapshot failed =
        paymentSnapshot(
            "pay_2", ReportingPaymentStatus.FAILED, BookingChannel.ONLINE, 100000, SeatGrade.R);
    when(reportingReadPort.findReconciliationPayments(eq(null), any(), any()))
        .thenReturn(List.of(success, failed));
    when(reportingReadPort.findDashboardGames()).thenReturn(List.of(gameSnapshot(1L)));
    when(reportingReadPort.findDashboardOpenStatusGames(12)).thenReturn(List.of(game));
    when(reportingReadPort.findDashboardFailures())
        .thenReturn(new ReportingDashboardFailureSnapshot(3L, 4L));

    var response = adminOpsReportService.getDashboard();

    assertThat(response.money().grossRevenue()).isEqualTo(100000);
    assertThat(response.failures().paymentFailureCount()).isEqualTo(1);
    assertThat(response.failures().notificationFailureCount()).isEqualTo(3);
    assertThat(response.failures().pendingInquiryCount()).isEqualTo(4);
    assertThat(response.games().getFirst().openStatus()).isEqualTo("OPEN");
    verify(reportingReadPort).findDashboardOpenStatusGames(12);
  }

  private ReportingGameSnapshot gameSnapshot(Long gameId) {
    return new ReportingGameSnapshot(
        gameId,
        "Home",
        "Away",
        "Stadium",
        OffsetDateTime.parse("2026-06-15T18:30:00+09:00"),
        GameStatus.SCHEDULED);
  }

  private ReportingDashboardGameSnapshot dashboardGameSnapshot(Long gameId) {
    return new ReportingDashboardGameSnapshot(
        gameId,
        "Home",
        "Away",
        "Stadium",
        OffsetDateTime.parse("2026-06-15T18:30:00+09:00"),
        GameStatus.SCHEDULED,
        10080,
        30);
  }

  private ReportingPaymentSnapshot paymentSnapshot(
      String paymentRequestId,
      ReportingPaymentStatus status,
      BookingChannel channel,
      int amount,
      SeatGrade grade) {
    return new ReportingPaymentSnapshot(
        paymentRequestId,
        null,
        status,
        amount,
        ReportingPaymentMethodType.CARD,
        channel,
        1L,
        grade);
  }
}

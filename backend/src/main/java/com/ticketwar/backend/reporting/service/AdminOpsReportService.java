package com.ticketwar.backend.reporting.service;

import com.ticketwar.backend.booking.entity.BookingChannel;
import com.ticketwar.backend.game.entity.GameStatus;
import com.ticketwar.backend.game.entity.SeatGrade;
import com.ticketwar.backend.integration.reporting.ReportingReadPort;
import com.ticketwar.backend.integration.reporting.projection.ReportingDashboardGameSnapshot;
import com.ticketwar.backend.integration.reporting.projection.ReportingGameSnapshot;
import com.ticketwar.backend.integration.reporting.projection.ReportingPaymentSnapshot;
import com.ticketwar.backend.integration.reporting.projection.ReportingPaymentStatus;
import com.ticketwar.backend.integration.reporting.projection.ReportingSeatSnapshot;
import com.ticketwar.backend.integration.reporting.projection.ReportingSettlementSnapshot;
import com.ticketwar.backend.reporting.dto.AdminOpsChannelReportDto;
import com.ticketwar.backend.reporting.dto.AdminOpsDashboardFailureDto;
import com.ticketwar.backend.reporting.dto.AdminOpsDashboardMetricDto;
import com.ticketwar.backend.reporting.dto.AdminOpsDashboardMoneyDto;
import com.ticketwar.backend.reporting.dto.AdminOpsDashboardOpenStatusDto;
import com.ticketwar.backend.reporting.dto.AdminOpsDashboardQueueDto;
import com.ticketwar.backend.reporting.dto.AdminOpsDashboardResponseDto;
import com.ticketwar.backend.reporting.dto.AdminOpsGameReportDto;
import com.ticketwar.backend.reporting.dto.AdminOpsReportResponseDto;
import com.ticketwar.backend.reporting.dto.AdminOpsReportTotalsDto;
import com.ticketwar.backend.reporting.dto.AdminOpsSeatGradeReportDto;
import com.ticketwar.backend.traffic.service.QueueTokenService;
import java.time.Clock;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class AdminOpsReportService {

  private static final int DASHBOARD_OPEN_STATUS_GAME_LIMIT = 12;

  private final ReportingReadPort reportingReadPort;
  private final QueueTokenService queueTokenService;
  private final Clock clock;

  public AdminOpsReportService(
      ReportingReadPort reportingReadPort, QueueTokenService queueTokenService, Clock clock) {
    this.reportingReadPort = reportingReadPort;
    this.queueTokenService = queueTokenService;
    this.clock = clock;
  }

  public AdminOpsReportResponseDto getReport(
      OffsetDateTime from, OffsetDateTime to, GameStatus status) {
    List<ReportingGameSnapshot> games = reportingReadPort.findOpsReportGames(from, to, status);
    List<Long> gameIds = games.stream().map(ReportingGameSnapshot::gameId).toList();

    Map<Long, GameAccumulator> accumulators = new LinkedHashMap<>();
    games.forEach(game -> accumulators.put(game.gameId(), new GameAccumulator(game)));

    if (!gameIds.isEmpty()) {
      addSeats(accumulators, reportingReadPort.findSeatsByGameIds(gameIds));
      addPayments(accumulators, reportingReadPort.findOpsReportPayments(gameIds));
      addSettlements(accumulators, reportingReadPort.findSettlementsByGameIds(gameIds));
    }

    List<AdminOpsGameReportDto> gameReports =
        accumulators.values().stream().map(GameAccumulator::toReport).toList();
    return new AdminOpsReportResponseDto(
        from, to, status == null ? null : status.name(), toTotals(gameReports), gameReports);
  }

  public AdminOpsDashboardResponseDto getDashboard() {
    OffsetDateTime now = OffsetDateTime.now(clock);
    ZoneId zone = clock.getZone();
    OffsetDateTime dayStart = LocalDate.now(clock).atStartOfDay(zone).toOffsetDateTime();
    List<ReportingPaymentSnapshot> todayPayments =
        reportingReadPort.findReconciliationPayments(null, dayStart, now);
    List<ReportingGameSnapshot> queueGames = reportingReadPort.findDashboardGames();
    List<ReportingDashboardGameSnapshot> openStatusGames =
        reportingReadPort.findDashboardOpenStatusGames(DASHBOARD_OPEN_STATUS_GAME_LIMIT);
    return new AdminOpsDashboardResponseDto(
        now,
        toDashboardMoney(todayPayments),
        toDashboardQueue(queueGames),
        toDashboardFailures(todayPayments),
        openStatusGames.stream().map(game -> toOpenStatus(game, now)).toList(),
        dashboardMetrics());
  }

  private AdminOpsDashboardMoneyDto toDashboardMoney(List<ReportingPaymentSnapshot> payments) {
    long grossRevenue = 0;
    long refundAmount = 0;
    long successCount = 0;
    for (ReportingPaymentSnapshot payment : payments) {
      if (payment.isSuccess()) {
        grossRevenue += payment.amount();
        successCount++;
      } else if (payment.isCancelled()) {
        refundAmount += payment.amount();
      }
    }
    return new AdminOpsDashboardMoneyDto(
        grossRevenue, refundAmount, grossRevenue - refundAmount, successCount);
  }

  private AdminOpsDashboardQueueDto toDashboardQueue(List<ReportingGameSnapshot> games) {
    long activePermits = 0;
    long waitingPermits = 0;
    long availablePermits = 0;
    int maxConcurrentPermits = 0;
    for (ReportingGameSnapshot game : games) {
      try {
        var status = queueTokenService.getStatus(game.gameId());
        activePermits += status.activePermits();
        waitingPermits += queueTokenService.waitingPermits(game.gameId());
        availablePermits += status.availablePermits();
        maxConcurrentPermits += status.maxConcurrentPermits();
      } catch (RuntimeException ignored) {
        // Dashboard should stay available even if Redis-backed queue counters are temporarily
        // unavailable.
      }
    }
    return new AdminOpsDashboardQueueDto(
        activePermits, waitingPermits, availablePermits, maxConcurrentPermits);
  }

  private AdminOpsDashboardFailureDto toDashboardFailures(List<ReportingPaymentSnapshot> payments) {
    long failedPayments =
        payments.stream().filter(payment -> payment.isFailed() || payment.isTimeout()).count();
    long totalFinalPayments =
        payments.stream().filter(ReportingPaymentSnapshot::isFinalized).count();
    double failureRate =
        totalFinalPayments == 0
            ? 0.0
            : Math.round(failedPayments * 10000.0 / totalFinalPayments) / 100.0;
    var externalFailures = reportingReadPort.findDashboardFailures();
    return new AdminOpsDashboardFailureDto(
        failedPayments,
        failureRate,
        externalFailures.notificationFailureCount(),
        externalFailures.pendingInquiryCount());
  }

  private AdminOpsDashboardOpenStatusDto toOpenStatus(
      ReportingDashboardGameSnapshot game, OffsetDateTime now) {
    OffsetDateTime openAt =
        com.ticketwar.backend.reservation.service.BaseballBookingSchedule.generalOpenAt(
            game.startsAt(), game.openMinutesBeforeGame());
    OffsetDateTime closeAt = game.startsAt().minusMinutes(game.closeMinutesBeforeGame());
    return new AdminOpsDashboardOpenStatusDto(
        game.gameId(),
        game.matchName(),
        game.stadiumName(),
        game.startsAt(),
        game.status().name(),
        resolveOpenStatus(game, openAt, closeAt, now));
  }

  private String resolveOpenStatus(
      ReportingDashboardGameSnapshot game,
      OffsetDateTime openAt,
      OffsetDateTime closeAt,
      OffsetDateTime now) {
    if (game.status() == GameStatus.CANCELED) {
      return "CANCELED";
    }
    if (game.status() == GameStatus.POSTPONED) {
      return "POSTPONED";
    }
    if (now.isBefore(openAt)) {
      return "SCHEDULED";
    }
    if (now.isAfter(closeAt)) {
      return "CLOSED";
    }
    return "OPEN";
  }

  private List<AdminOpsDashboardMetricDto> dashboardMetrics() {
    return List.of(
        new AdminOpsDashboardMetricDto("ticketwar.hold", "좌석 Hold 성공/실패 counter", "Micrometer"),
        new AdminOpsDashboardMetricDto("ticketwar.payment", "결제 성공/실패/취소 counter", "Micrometer"),
        new AdminOpsDashboardMetricDto("ticketwar.webhook", "웹훅 중복/실패 counter", "Micrometer"),
        new AdminOpsDashboardMetricDto(
            "ticketwar.notification.retry", "알림 재시도 counter", "Micrometer"),
        new AdminOpsDashboardMetricDto(
            "ticketwar.notification.failure", "알림 실패 counter", "Micrometer"));
  }

  private void addSeats(
      Map<Long, GameAccumulator> accumulators, Collection<ReportingSeatSnapshot> seats) {
    for (ReportingSeatSnapshot seat : seats) {
      GameAccumulator accumulator = accumulators.get(seat.gameId());
      if (accumulator != null) {
        accumulator.addSeat(seat);
      }
    }
  }

  private void addPayments(
      Map<Long, GameAccumulator> accumulators, Collection<ReportingPaymentSnapshot> payments) {
    for (ReportingPaymentSnapshot payment : payments) {
      GameAccumulator accumulator = accumulators.get(payment.gameId());
      if (accumulator != null) {
        accumulator.addPayment(payment);
      }
    }
  }

  private void addSettlements(
      Map<Long, GameAccumulator> accumulators,
      Collection<ReportingSettlementSnapshot> settlements) {
    for (ReportingSettlementSnapshot settlement : settlements) {
      GameAccumulator accumulator = accumulators.get(settlement.gameId());
      if (accumulator != null) {
        accumulator.settlement = settlement;
      }
    }
  }

  private AdminOpsReportTotalsDto toTotals(List<AdminOpsGameReportDto> games) {
    long soldTicketCount = 0;
    long cancelledTicketCount = 0;
    long grossRevenue = 0;
    long refundAmount = 0;

    for (AdminOpsGameReportDto game : games) {
      soldTicketCount += game.soldTicketCount();
      cancelledTicketCount += game.cancelledTicketCount();
      grossRevenue += game.grossRevenue();
      refundAmount += game.refundAmount();
    }

    return new AdminOpsReportTotalsDto(
        games.size(),
        soldTicketCount,
        cancelledTicketCount,
        grossRevenue,
        refundAmount,
        grossRevenue - refundAmount);
  }

  private static class GameAccumulator {
    private final ReportingGameSnapshot game;
    private final EnumMap<BookingChannel, MoneyCounter> channelCounters =
        new EnumMap<>(BookingChannel.class);
    private final EnumMap<SeatGrade, SeatGradeCounter> gradeCounters =
        new EnumMap<>(SeatGrade.class);
    private long totalSeatCount;
    private long soldTicketCount;
    private long cancelledTicketCount;
    private long grossRevenue;
    private long refundAmount;
    private ReportingSettlementSnapshot settlement;

    private GameAccumulator(ReportingGameSnapshot game) {
      this.game = game;
    }

    private void addSeat(ReportingSeatSnapshot seat) {
      totalSeatCount++;
      gradeCounter(seat.grade()).totalSeatCount++;
    }

    private void addPayment(ReportingPaymentSnapshot payment) {
      if (payment.status() != ReportingPaymentStatus.SUCCESS
          && payment.status() != ReportingPaymentStatus.CANCELLED) {
        return;
      }

      long amount = payment.amount();
      BookingChannel channel = payment.bookingChannel();
      SeatGrade grade = payment.seatGrade();
      MoneyCounter channelCounter = channelCounter(channel);
      SeatGradeCounter gradeCounter = gradeCounter(grade);

      grossRevenue += amount;
      channelCounter.grossRevenue += amount;
      gradeCounter.grossRevenue += amount;

      if (payment.isSuccess()) {
        soldTicketCount++;
        channelCounter.soldTicketCount++;
        gradeCounter.soldSeatCount++;
        return;
      }

      cancelledTicketCount++;
      refundAmount += amount;
      channelCounter.cancelledTicketCount++;
      channelCounter.refundAmount += amount;
      gradeCounter.refundAmount += amount;
    }

    private MoneyCounter channelCounter(BookingChannel channel) {
      return channelCounters.computeIfAbsent(channel, ignored -> new MoneyCounter());
    }

    private SeatGradeCounter gradeCounter(SeatGrade grade) {
      return gradeCounters.computeIfAbsent(grade, ignored -> new SeatGradeCounter());
    }

    private AdminOpsGameReportDto toReport() {
      return new AdminOpsGameReportDto(
          game.gameId(),
          game.homeTeam(),
          game.awayTeam(),
          game.stadiumName(),
          game.startsAt(),
          game.status(),
          totalSeatCount,
          soldTicketCount,
          cancelledTicketCount,
          grossRevenue,
          refundAmount,
          grossRevenue - refundAmount,
          settlement == null ? "OPEN" : settlement.status(),
          settlement == null ? "WARNING" : settlement.validationStatus(),
          settlement == null ? null : settlement.closedAt(),
          toChannelReports(),
          toSeatGradeReports());
    }

    private List<AdminOpsChannelReportDto> toChannelReports() {
      List<AdminOpsChannelReportDto> reports = new ArrayList<>();
      for (BookingChannel channel : BookingChannel.values()) {
        MoneyCounter counter = channelCounters.get(channel);
        if (counter != null && counter.hasActivity()) {
          reports.add(counter.toChannelReport(channel));
        }
      }
      return reports;
    }

    private List<AdminOpsSeatGradeReportDto> toSeatGradeReports() {
      List<AdminOpsSeatGradeReportDto> reports = new ArrayList<>();
      for (SeatGrade grade : SeatGrade.values()) {
        SeatGradeCounter counter = gradeCounters.get(grade);
        if (counter != null && counter.hasActivity()) {
          reports.add(counter.toSeatGradeReport(grade));
        }
      }
      return reports;
    }
  }

  private static class MoneyCounter {
    private long soldTicketCount;
    private long cancelledTicketCount;
    private long grossRevenue;
    private long refundAmount;

    private boolean hasActivity() {
      return soldTicketCount > 0
          || cancelledTicketCount > 0
          || grossRevenue > 0
          || refundAmount > 0;
    }

    private AdminOpsChannelReportDto toChannelReport(BookingChannel channel) {
      return new AdminOpsChannelReportDto(
          channel,
          soldTicketCount,
          cancelledTicketCount,
          grossRevenue,
          refundAmount,
          grossRevenue - refundAmount);
    }
  }

  private static class SeatGradeCounter {
    private long totalSeatCount;
    private long soldSeatCount;
    private long grossRevenue;
    private long refundAmount;

    private boolean hasActivity() {
      return totalSeatCount > 0 || soldSeatCount > 0 || grossRevenue > 0 || refundAmount > 0;
    }

    private AdminOpsSeatGradeReportDto toSeatGradeReport(SeatGrade grade) {
      return new AdminOpsSeatGradeReportDto(
          grade,
          totalSeatCount,
          soldSeatCount,
          salesRate(),
          grossRevenue,
          refundAmount,
          grossRevenue - refundAmount);
    }

    private double salesRate() {
      if (totalSeatCount == 0) {
        return 0.0;
      }
      return Math.round((soldSeatCount * 10000.0) / totalSeatCount) / 100.0;
    }
  }
}

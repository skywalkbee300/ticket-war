package com.ticketwar.backend.reporting.service;

import com.ticketwar.backend.booking.entity.BookingChannel;
import com.ticketwar.backend.game.entity.Game;
import com.ticketwar.backend.game.entity.GameStatus;
import com.ticketwar.backend.game.entity.Seat;
import com.ticketwar.backend.game.entity.SeatGrade;
import com.ticketwar.backend.game.repository.GameRepository;
import com.ticketwar.backend.game.repository.SeatRepository;
import com.ticketwar.backend.notification.entity.NotificationEmailStatus;
import com.ticketwar.backend.notification.entity.NotificationSmsStatus;
import com.ticketwar.backend.notification.repository.UserNotificationRepository;
import com.ticketwar.backend.payment.entity.Payment;
import com.ticketwar.backend.payment.entity.PaymentStatus;
import com.ticketwar.backend.payment.repository.PaymentRepository;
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
import com.ticketwar.backend.reporting.entity.GameSettlement;
import com.ticketwar.backend.reporting.repository.GameSettlementRepository;
import com.ticketwar.backend.reservation.service.ReservationPolicyService;
import com.ticketwar.backend.reservation.service.ReservationPolicySnapshot;
import com.ticketwar.backend.supportinquiry.entity.SupportInquiryStatus;
import com.ticketwar.backend.supportinquiry.repository.SupportInquiryRepository;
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

  private static final List<PaymentStatus> REPORT_PAYMENT_STATUSES =
      List.of(PaymentStatus.SUCCESS, PaymentStatus.CANCELLED);

  private final GameRepository gameRepository;
  private final SeatRepository seatRepository;
  private final PaymentRepository paymentRepository;
  private final GameSettlementRepository gameSettlementRepository;
  private final QueueTokenService queueTokenService;
  private final UserNotificationRepository userNotificationRepository;
  private final SupportInquiryRepository supportInquiryRepository;
  private final ReservationPolicyService reservationPolicyService;
  private final Clock clock;

  public AdminOpsReportService(
      GameRepository gameRepository,
      SeatRepository seatRepository,
      PaymentRepository paymentRepository,
      GameSettlementRepository gameSettlementRepository,
      QueueTokenService queueTokenService,
      UserNotificationRepository userNotificationRepository,
      SupportInquiryRepository supportInquiryRepository,
      ReservationPolicyService reservationPolicyService,
      Clock clock) {
    this.gameRepository = gameRepository;
    this.seatRepository = seatRepository;
    this.paymentRepository = paymentRepository;
    this.gameSettlementRepository = gameSettlementRepository;
    this.queueTokenService = queueTokenService;
    this.userNotificationRepository = userNotificationRepository;
    this.supportInquiryRepository = supportInquiryRepository;
    this.reservationPolicyService = reservationPolicyService;
    this.clock = clock;
  }

  public AdminOpsReportResponseDto getReport(
      OffsetDateTime from, OffsetDateTime to, GameStatus status) {
    List<Game> games = gameRepository.findOpsReportGames(from, to, status);
    List<Long> gameIds = games.stream().map(Game::getId).toList();

    Map<Long, GameAccumulator> accumulators = new LinkedHashMap<>();
    games.forEach(game -> accumulators.put(game.getId(), new GameAccumulator(game)));

    if (!gameIds.isEmpty()) {
      addSeats(accumulators, seatRepository.findAllByGameIds(gameIds));
      addPayments(
          accumulators, paymentRepository.findOpsReportPayments(gameIds, REPORT_PAYMENT_STATUSES));
      addSettlements(accumulators, gameSettlementRepository.findAllByGameIds(gameIds));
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
    List<Payment> todayPayments = paymentRepository.findReconciliationPayments(null, dayStart, now);
    List<Game> games = gameRepository.findAllByOrderByStartsAtAsc();
    return new AdminOpsDashboardResponseDto(
        now,
        toDashboardMoney(todayPayments),
        toDashboardQueue(games),
        toDashboardFailures(todayPayments),
        games.stream().limit(12).map(game -> toOpenStatus(game, now)).toList(),
        dashboardMetrics());
  }

  private AdminOpsDashboardMoneyDto toDashboardMoney(List<Payment> payments) {
    long grossRevenue = 0;
    long refundAmount = 0;
    long successCount = 0;
    for (Payment payment : payments) {
      if (payment.getStatus() == PaymentStatus.SUCCESS) {
        grossRevenue += payment.getAmount();
        successCount++;
      } else if (payment.getStatus() == PaymentStatus.CANCELLED) {
        refundAmount += payment.getAmount();
      }
    }
    return new AdminOpsDashboardMoneyDto(
        grossRevenue, refundAmount, grossRevenue - refundAmount, successCount);
  }

  private AdminOpsDashboardQueueDto toDashboardQueue(List<Game> games) {
    long activePermits = 0;
    long waitingPermits = 0;
    long availablePermits = 0;
    int maxConcurrentPermits = 0;
    for (Game game : games) {
      try {
        var status = queueTokenService.getStatus(game.getId());
        activePermits += status.activePermits();
        waitingPermits += queueTokenService.waitingPermits(game.getId());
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

  private AdminOpsDashboardFailureDto toDashboardFailures(List<Payment> payments) {
    long failedPayments =
        payments.stream()
            .filter(
                payment ->
                    payment.getStatus() == PaymentStatus.FAILED
                        || payment.getStatus() == PaymentStatus.TIMEOUT)
            .count();
    long totalFinalPayments =
        payments.stream().filter(payment -> payment.getStatus() != PaymentStatus.READY).count();
    double failureRate =
        totalFinalPayments == 0
            ? 0.0
            : Math.round(failedPayments * 10000.0 / totalFinalPayments) / 100.0;
    long notificationFailures =
        userNotificationRepository.countByEmailStatusIn(
                List.of(NotificationEmailStatus.FAILED, NotificationEmailStatus.PERMANENTLY_FAILED))
            + userNotificationRepository.countBySmsStatusIn(
                List.of(NotificationSmsStatus.FAILED, NotificationSmsStatus.PERMANENTLY_FAILED));
    long pendingInquiries =
        supportInquiryRepository.countByStatusIn(
            List.of(SupportInquiryStatus.RECEIVED, SupportInquiryStatus.IN_PROGRESS));
    return new AdminOpsDashboardFailureDto(
        failedPayments, failureRate, notificationFailures, pendingInquiries);
  }

  private AdminOpsDashboardOpenStatusDto toOpenStatus(Game game, OffsetDateTime now) {
    ReservationPolicySnapshot policy = reservationPolicyService.resolveForGame(game);
    OffsetDateTime openAt = game.getStartsAt().minusMinutes(policy.openMinutesBeforeGame());
    OffsetDateTime closeAt = game.getStartsAt().minusMinutes(policy.closeMinutesBeforeGame());
    return new AdminOpsDashboardOpenStatusDto(
        game.getId(),
        game.getHomeTeam() + " vs " + game.getAwayTeam(),
        game.getStadiumName(),
        game.getStartsAt(),
        game.getStatus().name(),
        resolveOpenStatus(game, openAt, closeAt, now));
  }

  private String resolveOpenStatus(
      Game game, OffsetDateTime openAt, OffsetDateTime closeAt, OffsetDateTime now) {
    if (game.getStatus() == GameStatus.CANCELED) {
      return "CANCELED";
    }
    if (game.getStatus() == GameStatus.POSTPONED) {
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

  private void addSeats(Map<Long, GameAccumulator> accumulators, Collection<Seat> seats) {
    for (Seat seat : seats) {
      GameAccumulator accumulator = accumulators.get(seat.getGame().getId());
      if (accumulator != null) {
        accumulator.addSeat(seat);
      }
    }
  }

  private void addPayments(Map<Long, GameAccumulator> accumulators, Collection<Payment> payments) {
    for (Payment payment : payments) {
      Long gameId = payment.getReservation().getGame().getId();
      GameAccumulator accumulator = accumulators.get(gameId);
      if (accumulator != null) {
        accumulator.addPayment(payment);
      }
    }
  }

  private void addSettlements(
      Map<Long, GameAccumulator> accumulators, Collection<GameSettlement> settlements) {
    for (GameSettlement settlement : settlements) {
      GameAccumulator accumulator = accumulators.get(settlement.getGame().getId());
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
    private final Game game;
    private final EnumMap<BookingChannel, MoneyCounter> channelCounters =
        new EnumMap<>(BookingChannel.class);
    private final EnumMap<SeatGrade, SeatGradeCounter> gradeCounters =
        new EnumMap<>(SeatGrade.class);
    private long totalSeatCount;
    private long soldTicketCount;
    private long cancelledTicketCount;
    private long grossRevenue;
    private long refundAmount;
    private GameSettlement settlement;

    private GameAccumulator(Game game) {
      this.game = game;
    }

    private void addSeat(Seat seat) {
      totalSeatCount++;
      gradeCounter(seat.getGrade()).totalSeatCount++;
    }

    private void addPayment(Payment payment) {
      if (payment.getStatus() != PaymentStatus.SUCCESS
          && payment.getStatus() != PaymentStatus.CANCELLED) {
        return;
      }

      long amount = payment.getAmount();
      BookingChannel channel = payment.getBookingChannel();
      SeatGrade grade = payment.getReservation().getSeat().getGrade();
      MoneyCounter channelCounter = channelCounter(channel);
      SeatGradeCounter gradeCounter = gradeCounter(grade);

      grossRevenue += amount;
      channelCounter.grossRevenue += amount;
      gradeCounter.grossRevenue += amount;

      if (payment.getStatus() == PaymentStatus.SUCCESS) {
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
          game.getId(),
          game.getHomeTeam(),
          game.getAwayTeam(),
          game.getStadiumName(),
          game.getStartsAt(),
          game.getStatus(),
          totalSeatCount,
          soldTicketCount,
          cancelledTicketCount,
          grossRevenue,
          refundAmount,
          grossRevenue - refundAmount,
          settlement == null ? "OPEN" : settlement.getStatus().name(),
          settlement == null ? "WARNING" : settlement.getValidationStatus().name(),
          settlement == null ? null : settlement.getClosedAt(),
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

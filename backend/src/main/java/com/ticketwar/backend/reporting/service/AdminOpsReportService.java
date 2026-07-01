package com.ticketwar.backend.reporting.service;

import com.ticketwar.backend.booking.entity.BookingChannel;
import com.ticketwar.backend.game.entity.Game;
import com.ticketwar.backend.game.entity.GameStatus;
import com.ticketwar.backend.game.entity.Seat;
import com.ticketwar.backend.game.entity.SeatGrade;
import com.ticketwar.backend.game.repository.GameRepository;
import com.ticketwar.backend.game.repository.SeatRepository;
import com.ticketwar.backend.payment.entity.Payment;
import com.ticketwar.backend.payment.entity.PaymentStatus;
import com.ticketwar.backend.payment.repository.PaymentRepository;
import com.ticketwar.backend.reporting.dto.AdminOpsChannelReportDto;
import com.ticketwar.backend.reporting.dto.AdminOpsGameReportDto;
import com.ticketwar.backend.reporting.dto.AdminOpsReportResponseDto;
import com.ticketwar.backend.reporting.dto.AdminOpsReportTotalsDto;
import com.ticketwar.backend.reporting.dto.AdminOpsSeatGradeReportDto;
import com.ticketwar.backend.reporting.entity.GameSettlement;
import com.ticketwar.backend.reporting.repository.GameSettlementRepository;
import java.time.OffsetDateTime;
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

  public AdminOpsReportService(
      GameRepository gameRepository,
      SeatRepository seatRepository,
      PaymentRepository paymentRepository,
      GameSettlementRepository gameSettlementRepository) {
    this.gameRepository = gameRepository;
    this.seatRepository = seatRepository;
    this.paymentRepository = paymentRepository;
    this.gameSettlementRepository = gameSettlementRepository;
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

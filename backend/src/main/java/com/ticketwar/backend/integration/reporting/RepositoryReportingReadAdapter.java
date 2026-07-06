package com.ticketwar.backend.integration.reporting;

import com.ticketwar.backend.game.entity.Game;
import com.ticketwar.backend.game.entity.GameStatus;
import com.ticketwar.backend.game.entity.Seat;
import com.ticketwar.backend.game.repository.GameRepository;
import com.ticketwar.backend.game.repository.SeatRepository;
import com.ticketwar.backend.integration.reporting.projection.ReportingDashboardFailureSnapshot;
import com.ticketwar.backend.integration.reporting.projection.ReportingDashboardGameSnapshot;
import com.ticketwar.backend.integration.reporting.projection.ReportingGameSnapshot;
import com.ticketwar.backend.integration.reporting.projection.ReportingPaymentMethodType;
import com.ticketwar.backend.integration.reporting.projection.ReportingPaymentSnapshot;
import com.ticketwar.backend.integration.reporting.projection.ReportingPaymentStatus;
import com.ticketwar.backend.integration.reporting.projection.ReportingSeatSnapshot;
import com.ticketwar.backend.integration.reporting.projection.ReportingSettlementSnapshot;
import com.ticketwar.backend.notification.entity.NotificationEmailStatus;
import com.ticketwar.backend.notification.entity.NotificationSmsStatus;
import com.ticketwar.backend.notification.repository.UserNotificationRepository;
import com.ticketwar.backend.payment.entity.Payment;
import com.ticketwar.backend.payment.entity.PaymentStatus;
import com.ticketwar.backend.payment.repository.PaymentRepository;
import com.ticketwar.backend.reporting.entity.GameSettlement;
import com.ticketwar.backend.reporting.repository.GameSettlementRepository;
import com.ticketwar.backend.reservation.service.ReservationPolicyService;
import com.ticketwar.backend.supportinquiry.entity.SupportInquiryStatus;
import com.ticketwar.backend.supportinquiry.repository.SupportInquiryRepository;
import java.time.OffsetDateTime;
import java.util.Collection;
import java.util.List;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Component;

@Component
public class RepositoryReportingReadAdapter implements ReportingReadPort {

  private static final List<PaymentStatus> REPORT_PAYMENT_STATUSES =
      List.of(PaymentStatus.SUCCESS, PaymentStatus.CANCELLED);

  private final GameRepository gameRepository;
  private final SeatRepository seatRepository;
  private final PaymentRepository paymentRepository;
  private final GameSettlementRepository gameSettlementRepository;
  private final UserNotificationRepository userNotificationRepository;
  private final SupportInquiryRepository supportInquiryRepository;
  private final ReservationPolicyService reservationPolicyService;

  public RepositoryReportingReadAdapter(
      GameRepository gameRepository,
      SeatRepository seatRepository,
      PaymentRepository paymentRepository,
      GameSettlementRepository gameSettlementRepository,
      UserNotificationRepository userNotificationRepository,
      SupportInquiryRepository supportInquiryRepository,
      ReservationPolicyService reservationPolicyService) {
    this.gameRepository = gameRepository;
    this.seatRepository = seatRepository;
    this.paymentRepository = paymentRepository;
    this.gameSettlementRepository = gameSettlementRepository;
    this.userNotificationRepository = userNotificationRepository;
    this.supportInquiryRepository = supportInquiryRepository;
    this.reservationPolicyService = reservationPolicyService;
  }

  @Override
  public List<ReportingGameSnapshot> findOpsReportGames(
      OffsetDateTime from, OffsetDateTime to, GameStatus status) {
    return gameRepository.findOpsReportGames(from, to, status).stream()
        .map(this::toGameSnapshot)
        .toList();
  }

  @Override
  public List<ReportingGameSnapshot> findDashboardGames() {
    return gameRepository.findAllByOrderByStartsAtAsc().stream().map(this::toGameSnapshot).toList();
  }

  @Override
  public List<ReportingDashboardGameSnapshot> findDashboardOpenStatusGames(int limit) {
    if (limit <= 0) {
      return List.of();
    }
    return gameRepository.findAllByOrderByStartsAtAsc(PageRequest.of(0, limit)).stream()
        .map(this::toDashboardGameSnapshot)
        .toList();
  }

  @Override
  public List<ReportingSeatSnapshot> findSeatsByGameIds(Collection<Long> gameIds) {
    return seatRepository.findAllByGameIds(gameIds).stream().map(this::toSeatSnapshot).toList();
  }

  @Override
  public List<ReportingPaymentSnapshot> findOpsReportPayments(Collection<Long> gameIds) {
    return paymentRepository.findOpsReportPayments(gameIds, REPORT_PAYMENT_STATUSES).stream()
        .map(this::toPaymentSnapshot)
        .toList();
  }

  @Override
  public List<ReportingPaymentSnapshot> findReconciliationPayments(
      Long gameId, OffsetDateTime from, OffsetDateTime to) {
    return paymentRepository.findReconciliationPayments(gameId, from, to).stream()
        .map(this::toPaymentSnapshot)
        .toList();
  }

  @Override
  public List<ReportingSettlementSnapshot> findSettlementsByGameIds(Collection<Long> gameIds) {
    return gameSettlementRepository.findAllByGameIds(gameIds).stream()
        .map(this::toSettlementSnapshot)
        .toList();
  }

  @Override
  public ReportingDashboardFailureSnapshot findDashboardFailures() {
    long notificationFailures =
        userNotificationRepository.countByEmailStatusIn(
                List.of(NotificationEmailStatus.FAILED, NotificationEmailStatus.PERMANENTLY_FAILED))
            + userNotificationRepository.countBySmsStatusIn(
                List.of(NotificationSmsStatus.FAILED, NotificationSmsStatus.PERMANENTLY_FAILED));
    long pendingInquiries =
        supportInquiryRepository.countByStatusIn(
            List.of(SupportInquiryStatus.RECEIVED, SupportInquiryStatus.IN_PROGRESS));
    return new ReportingDashboardFailureSnapshot(notificationFailures, pendingInquiries);
  }

  private ReportingGameSnapshot toGameSnapshot(Game game) {
    return new ReportingGameSnapshot(
        game.getId(),
        game.getHomeTeam(),
        game.getAwayTeam(),
        game.getStadiumName(),
        game.getStartsAt(),
        game.getStatus());
  }

  private ReportingDashboardGameSnapshot toDashboardGameSnapshot(Game game) {
    var policy = reservationPolicyService.resolveForGame(game);
    return new ReportingDashboardGameSnapshot(
        game.getId(),
        game.getHomeTeam(),
        game.getAwayTeam(),
        game.getStadiumName(),
        game.getStartsAt(),
        game.getStatus(),
        policy.openMinutesBeforeGame(),
        policy.closeMinutesBeforeGame());
  }

  private ReportingSeatSnapshot toSeatSnapshot(Seat seat) {
    return new ReportingSeatSnapshot(seat.getGame().getId(), seat.getGrade());
  }

  private ReportingPaymentSnapshot toPaymentSnapshot(Payment payment) {
    return new ReportingPaymentSnapshot(
        payment.getPaymentRequestId(),
        payment.getProviderTransactionId(),
        ReportingPaymentStatus.from(payment.getStatus().name()),
        payment.getAmount(),
        payment.getPaymentMethodType() == null
            ? ReportingPaymentMethodType.UNKNOWN
            : ReportingPaymentMethodType.from(payment.getPaymentMethodType().name()),
        payment.getBookingChannel(),
        payment.getReservation().getGame().getId(),
        payment.getReservation().getSeat().getGrade());
  }

  private ReportingSettlementSnapshot toSettlementSnapshot(GameSettlement settlement) {
    return new ReportingSettlementSnapshot(
        settlement.getGame().getId(),
        settlement.getStatus().name(),
        settlement.getValidationStatus().name(),
        settlement.getClosedAt());
  }
}

package com.ticketwar.reportingservice.reporting.port;

import com.ticketwar.reportingservice.common.GameStatus;
import com.ticketwar.reportingservice.reporting.projection.ReportingDashboardFailureSnapshot;
import com.ticketwar.reportingservice.reporting.projection.ReportingDashboardGameSnapshot;
import com.ticketwar.reportingservice.reporting.projection.ReportingGameSnapshot;
import com.ticketwar.reportingservice.reporting.projection.ReportingPaymentSnapshot;
import com.ticketwar.reportingservice.reporting.projection.ReportingSeatSnapshot;
import com.ticketwar.reportingservice.reporting.projection.ReportingSettlementSnapshot;
import java.time.OffsetDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface ReportingReadPort {

  List<ReportingGameSnapshot> findOpsReportGames(
      OffsetDateTime from, OffsetDateTime to, GameStatus status);

  Optional<ReportingGameSnapshot> findGameById(Long gameId);

  List<ReportingDashboardGameSnapshot> findDashboardOpenStatusGames(int limit);

  List<ReportingSeatSnapshot> findSeatsByGameIds(Collection<Long> gameIds);

  List<ReportingPaymentSnapshot> findOpsReportPayments(Collection<Long> gameIds);

  List<ReportingPaymentSnapshot> findReconciliationPayments(
      Long gameId, OffsetDateTime from, OffsetDateTime to);

  List<ReportingSettlementSnapshot> findSettlementsByGameIds(Collection<Long> gameIds);

  ReportingDashboardFailureSnapshot findDashboardFailures();
}

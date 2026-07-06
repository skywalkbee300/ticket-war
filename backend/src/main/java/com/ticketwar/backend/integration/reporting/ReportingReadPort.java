package com.ticketwar.backend.integration.reporting;

import com.ticketwar.backend.game.entity.GameStatus;
import com.ticketwar.backend.integration.reporting.projection.ReportingDashboardFailureSnapshot;
import com.ticketwar.backend.integration.reporting.projection.ReportingDashboardGameSnapshot;
import com.ticketwar.backend.integration.reporting.projection.ReportingGameSnapshot;
import com.ticketwar.backend.integration.reporting.projection.ReportingPaymentSnapshot;
import com.ticketwar.backend.integration.reporting.projection.ReportingSeatSnapshot;
import com.ticketwar.backend.integration.reporting.projection.ReportingSettlementSnapshot;
import java.time.OffsetDateTime;
import java.util.Collection;
import java.util.List;

public interface ReportingReadPort {

  List<ReportingGameSnapshot> findOpsReportGames(
      OffsetDateTime from, OffsetDateTime to, GameStatus status);

  List<ReportingGameSnapshot> findDashboardGames();

  List<ReportingDashboardGameSnapshot> findDashboardOpenStatusGames(int limit);

  List<ReportingSeatSnapshot> findSeatsByGameIds(Collection<Long> gameIds);

  List<ReportingPaymentSnapshot> findOpsReportPayments(Collection<Long> gameIds);

  List<ReportingPaymentSnapshot> findReconciliationPayments(
      Long gameId, OffsetDateTime from, OffsetDateTime to);

  List<ReportingSettlementSnapshot> findSettlementsByGameIds(Collection<Long> gameIds);

  ReportingDashboardFailureSnapshot findDashboardFailures();
}

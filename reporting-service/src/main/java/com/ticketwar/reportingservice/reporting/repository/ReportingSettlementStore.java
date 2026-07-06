package com.ticketwar.reportingservice.reporting.repository;

import java.time.OffsetDateTime;
import java.util.Optional;

public interface ReportingSettlementStore {

  Optional<ReportingSettlementRecord> findByGameId(Long gameId);

  ReportingSettlementRecord upsertValidation(
      Long gameId,
      String validationStatus,
      int blockingIssueCount,
      int warningIssueCount,
      String validationMessage,
      OffsetDateTime now);

  ReportingSettlementRecord close(Long gameId, Long adminId, String reason, OffsetDateTime now);

  ReportingSettlementRecord reopen(Long gameId, Long adminId, String reason, OffsetDateTime now);

  void recordAuditLog(
      Long actorId,
      String actorRole,
      String action,
      String targetType,
      String targetId,
      String reason,
      String traceId,
      OffsetDateTime now);
}

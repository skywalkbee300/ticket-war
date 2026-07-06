package com.ticketwar.reportingservice.reporting.service;

import com.ticketwar.reportingservice.reporting.dto.AdminSettlementActionRequestDto;
import com.ticketwar.reportingservice.reporting.dto.AdminSettlementResponseDto;
import com.ticketwar.reportingservice.reporting.dto.AdminSettlementValidationIssueDto;
import com.ticketwar.reportingservice.reporting.dto.AdminSettlementValidationResponseDto;
import com.ticketwar.reportingservice.reporting.port.ReportingReadPort;
import com.ticketwar.reportingservice.reporting.projection.ReportingPaymentMethodType;
import com.ticketwar.reportingservice.reporting.projection.ReportingPaymentSnapshot;
import com.ticketwar.reportingservice.reporting.repository.ReportingSettlementRecord;
import com.ticketwar.reportingservice.reporting.repository.ReportingSettlementStore;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class AdminSettlementService {

  private final ReportingReadPort reportingReadPort;
  private final ReportingSettlementStore settlementStore;
  private final Clock clock;

  public AdminSettlementService(
      ReportingReadPort reportingReadPort, ReportingSettlementStore settlementStore, Clock clock) {
    this.reportingReadPort = reportingReadPort;
    this.settlementStore = settlementStore;
    this.clock = clock;
  }

  @Transactional(readOnly = true)
  public AdminSettlementResponseDto getSettlement(Long gameId) {
    ensureGameExists(gameId);
    return settlementStore
        .findByGameId(gameId)
        .map(this::toResponse)
        .orElseGet(() -> openResponse(gameId));
  }

  @Transactional
  public AdminSettlementValidationResponseDto validateSettlement(Long gameId) {
    ensureGameExists(gameId);
    List<ReportingPaymentSnapshot> payments =
        reportingReadPort.findReconciliationPayments(gameId, null, null);
    List<AdminSettlementValidationIssueDto> issues = buildIssues(payments);
    int blockingCount = countIssues(issues, "BLOCKING");
    int warningCount = countIssues(issues, "WARNING");
    String validationStatus = blockingCount > 0 ? "BLOCKED" : warningCount > 0 ? "WARNING" : "PASS";
    settlementStore.upsertValidation(
        gameId,
        validationStatus,
        blockingCount,
        warningCount,
        validationMessage(validationStatus),
        now());
    return new AdminSettlementValidationResponseDto(
        gameId, validationStatus, blockingCount, warningCount, issues);
  }

  @Transactional
  public AdminSettlementResponseDto closeSettlement(
      Long adminId, Long gameId, AdminSettlementActionRequestDto request, String traceId) {
    AdminSettlementValidationResponseDto validation = validateSettlement(gameId);
    if (validation.blockingIssueCount() > 0) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "정산 마감 전 해결해야 할 결제 이슈가 있습니다.");
    }

    String reason = request == null ? null : request.reason();
    OffsetDateTime closedAt = now();
    ReportingSettlementRecord settlement = settlementStore.close(gameId, adminId, reason, closedAt);
    settlementStore.recordAuditLog(
        adminId,
        "PAYMENT_ADMIN",
        "SETTLEMENT_CLOSED",
        "GAME",
        String.valueOf(gameId),
        reason,
        traceId,
        closedAt);
    return toResponse(settlement);
  }

  @Transactional
  public AdminSettlementResponseDto reopenSettlement(
      Long adminId, Long gameId, AdminSettlementActionRequestDto request, String traceId) {
    ensureGameExists(gameId);
    String reason = request == null ? null : request.reason();
    OffsetDateTime reopenedAt = now();
    ReportingSettlementRecord settlement =
        settlementStore.reopen(gameId, adminId, reason, reopenedAt);
    settlementStore.recordAuditLog(
        adminId,
        "PAYMENT_ADMIN",
        "SETTLEMENT_REOPENED",
        "GAME",
        String.valueOf(gameId),
        reason,
        traceId,
        reopenedAt);
    return toResponse(settlement);
  }

  private List<AdminSettlementValidationIssueDto> buildIssues(
      List<ReportingPaymentSnapshot> payments) {
    long pendingCount = payments.stream().filter(ReportingPaymentSnapshot::isReady).count();
    long timeoutCount = payments.stream().filter(ReportingPaymentSnapshot::isTimeout).count();
    long failedCount = payments.stream().filter(ReportingPaymentSnapshot::isFailed).count();
    long missingProviderTransactionCount =
        payments.stream()
            .filter(ReportingPaymentSnapshot::isSuccess)
            .filter(
                payment ->
                    payment.providerTransactionId() == null
                        || payment.providerTransactionId().isBlank())
            .count();
    long unknownPaymentMethodCount =
        payments.stream()
            .filter(ReportingPaymentSnapshot::isSuccess)
            .filter(payment -> payment.paymentMethodType() == ReportingPaymentMethodType.UNKNOWN)
            .count();

    List<AdminSettlementValidationIssueDto> issues = new ArrayList<>();
    if (pendingCount > 0) {
      issues.add(
          new AdminSettlementValidationIssueDto(
              "BLOCKING", "PAYMENT_PENDING", "아직 완료되지 않은 결제 요청이 있습니다.", pendingCount));
    }
    if (timeoutCount > 0) {
      issues.add(
          new AdminSettlementValidationIssueDto(
              "BLOCKING", "PAYMENT_TIMEOUT", "타임아웃 결제의 보상 처리 여부를 확인해야 합니다.", timeoutCount));
    }
    if (failedCount > 0) {
      issues.add(
          new AdminSettlementValidationIssueDto(
              "WARNING", "PAYMENT_FAILED", "실패 결제 내역이 있어 운영 검토가 필요합니다.", failedCount));
    }
    if (missingProviderTransactionCount > 0) {
      issues.add(
          new AdminSettlementValidationIssueDto(
              "WARNING",
              "PAYMENT_PROVIDER_TRANSACTION_MISSING",
              "PG 거래 ID가 없는 성공 결제 내역이 있어 대사 전 확인이 필요합니다.",
              missingProviderTransactionCount));
    }
    if (unknownPaymentMethodCount > 0) {
      issues.add(
          new AdminSettlementValidationIssueDto(
              "WARNING",
              "PAYMENT_METHOD_UNKNOWN",
              "결제수단이 식별되지 않은 성공 결제 내역이 있어 영수증/정산 표시 확인이 필요합니다.",
              unknownPaymentMethodCount));
    }
    return issues;
  }

  private int countIssues(List<AdminSettlementValidationIssueDto> issues, String severity) {
    return issues.stream()
        .filter(issue -> severity.equals(issue.severity()))
        .mapToInt(issue -> Math.toIntExact(issue.count()))
        .sum();
  }

  private String validationMessage(String status) {
    return switch (status) {
      case "PASS" -> "정산 마감 가능한 상태입니다.";
      case "WARNING" -> "정산 마감은 가능하지만 운영 검토가 필요한 항목이 있습니다.";
      default -> "정산 마감 전 해결해야 할 결제 이슈가 있습니다.";
    };
  }

  private void ensureGameExists(Long gameId) {
    if (gameId == null || reportingReadPort.findGameById(gameId).isEmpty()) {
      throw new ResponseStatusException(HttpStatus.NOT_FOUND, "경기를 찾을 수 없습니다.");
    }
  }

  private AdminSettlementResponseDto openResponse(Long gameId) {
    return new AdminSettlementResponseDto(
        gameId, "OPEN", "WARNING", 0, 0, "정산 검증이 필요합니다.", null, null, null, null, null, now());
  }

  private AdminSettlementResponseDto toResponse(ReportingSettlementRecord settlement) {
    return new AdminSettlementResponseDto(
        settlement.gameId(),
        settlement.status(),
        settlement.validationStatus(),
        settlement.blockingIssueCount(),
        settlement.warningIssueCount(),
        settlement.validationMessage(),
        settlement.closedBy(),
        settlement.closedAt(),
        settlement.reopenedBy(),
        settlement.reopenedAt(),
        settlement.reason(),
        settlement.updatedAt());
  }

  private OffsetDateTime now() {
    return OffsetDateTime.now(clock);
  }
}

package com.ticketwar.backend.reporting.service;

import com.ticketwar.backend.admin.audit.service.AdminAuditLogService;
import com.ticketwar.backend.game.entity.Game;
import com.ticketwar.backend.game.repository.GameRepository;
import com.ticketwar.backend.global.exception.BusinessException;
import com.ticketwar.backend.global.exception.CommonErrorCode;
import com.ticketwar.backend.integration.reporting.ReportingReadPort;
import com.ticketwar.backend.integration.reporting.SettlementPaymentProjectionPort;
import com.ticketwar.backend.integration.reporting.projection.ReportingPaymentMethodType;
import com.ticketwar.backend.integration.reporting.projection.ReportingPaymentSnapshot;
import com.ticketwar.backend.reporting.dto.AdminSettlementActionRequestDto;
import com.ticketwar.backend.reporting.dto.AdminSettlementResponseDto;
import com.ticketwar.backend.reporting.dto.AdminSettlementValidationIssueDto;
import com.ticketwar.backend.reporting.dto.AdminSettlementValidationResponseDto;
import com.ticketwar.backend.reporting.entity.GameSettlement;
import com.ticketwar.backend.reporting.entity.SettlementValidationStatus;
import com.ticketwar.backend.reporting.repository.GameSettlementRepository;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AdminSettlementService {

  private final GameRepository gameRepository;
  private final ReportingReadPort reportingReadPort;
  private final GameSettlementRepository gameSettlementRepository;
  private final AdminAuditLogService adminAuditLogService;
  private final SettlementPaymentProjectionPort settlementPaymentProjectionPort;
  private final Clock clock;

  public AdminSettlementService(
      GameRepository gameRepository,
      ReportingReadPort reportingReadPort,
      GameSettlementRepository gameSettlementRepository,
      AdminAuditLogService adminAuditLogService,
      SettlementPaymentProjectionPort settlementPaymentProjectionPort,
      Clock clock) {
    this.gameRepository = gameRepository;
    this.reportingReadPort = reportingReadPort;
    this.gameSettlementRepository = gameSettlementRepository;
    this.adminAuditLogService = adminAuditLogService;
    this.settlementPaymentProjectionPort = settlementPaymentProjectionPort;
    this.clock = clock;
  }

  @Transactional(readOnly = true)
  public AdminSettlementResponseDto getSettlement(Long gameId) {
    Game game = findGame(gameId);
    return gameSettlementRepository
        .findByGameId(game.getId())
        .map(this::toResponse)
        .orElseGet(() -> toResponse(GameSettlement.open(game, now())));
  }

  @Transactional
  public AdminSettlementValidationResponseDto validateSettlement(Long gameId) {
    Game game = findGame(gameId);
    List<ReportingPaymentSnapshot> payments =
        reportingReadPort.findReconciliationPayments(game.getId(), null, null);
    List<AdminSettlementValidationIssueDto> issues = buildIssues(payments);
    int blockingCount = countIssues(issues, "BLOCKING");
    int warningCount = countIssues(issues, "WARNING");
    SettlementValidationStatus status =
        blockingCount > 0
            ? SettlementValidationStatus.BLOCKED
            : warningCount > 0
                ? SettlementValidationStatus.WARNING
                : SettlementValidationStatus.PASS;
    GameSettlement settlement = getOrCreate(game);
    settlement.updateValidation(
        status, blockingCount, warningCount, validationMessage(status), now());
    return new AdminSettlementValidationResponseDto(
        game.getId(), status.name(), blockingCount, warningCount, issues);
  }

  @Transactional
  public AdminSettlementResponseDto closeSettlement(
      Long adminId, Long gameId, AdminSettlementActionRequestDto request) {
    AdminSettlementValidationResponseDto validation = validateSettlement(gameId);
    if (validation.blockingIssueCount() > 0) {
      throw new BusinessException(CommonErrorCode.INVALID_REQUEST, "정산 마감 전 해결해야 할 결제 이슈가 있습니다.");
    }

    GameSettlement settlement =
        gameSettlementRepository
            .findByGameId(gameId)
            .orElseThrow(() -> new BusinessException(CommonErrorCode.NOT_FOUND));
    settlement.close(adminId, request == null ? null : request.reason(), now());
    settlementPaymentProjectionPort.syncGamePayments(gameId);
    adminAuditLogService.record(
        adminId,
        "PAYMENT_ADMIN",
        "SETTLEMENT_CLOSED",
        "GAME",
        String.valueOf(gameId),
        request == null ? null : request.reason());
    return toResponse(settlement);
  }

  @Transactional
  public AdminSettlementResponseDto reopenSettlement(
      Long adminId, Long gameId, AdminSettlementActionRequestDto request) {
    Game game = findGame(gameId);
    GameSettlement settlement = getOrCreate(game);
    settlement.reopen(adminId, request == null ? null : request.reason(), now());
    settlementPaymentProjectionPort.syncGamePayments(gameId);
    adminAuditLogService.record(
        adminId,
        "PAYMENT_ADMIN",
        "SETTLEMENT_REOPENED",
        "GAME",
        String.valueOf(gameId),
        request == null ? null : request.reason());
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

  private String validationMessage(SettlementValidationStatus status) {
    return switch (status) {
      case PASS -> "정산 마감 가능한 상태입니다.";
      case WARNING -> "정산 마감은 가능하지만 운영 검토가 필요한 항목이 있습니다.";
      case BLOCKED -> "정산 마감 전 해결해야 할 결제 이슈가 있습니다.";
    };
  }

  private GameSettlement getOrCreate(Game game) {
    return gameSettlementRepository
        .findByGameId(game.getId())
        .orElseGet(() -> gameSettlementRepository.save(GameSettlement.open(game, now())));
  }

  private Game findGame(Long gameId) {
    if (gameId == null) {
      throw new BusinessException(CommonErrorCode.INVALID_REQUEST);
    }
    return gameRepository
        .findById(gameId)
        .orElseThrow(() -> new BusinessException(CommonErrorCode.NOT_FOUND));
  }

  private AdminSettlementResponseDto toResponse(GameSettlement settlement) {
    return new AdminSettlementResponseDto(
        settlement.getGame().getId(),
        settlement.getStatus().name(),
        settlement.getValidationStatus().name(),
        settlement.getBlockingIssueCount(),
        settlement.getWarningIssueCount(),
        settlement.getValidationMessage(),
        settlement.getClosedBy(),
        settlement.getClosedAt(),
        settlement.getReopenedBy(),
        settlement.getReopenedAt(),
        settlement.getReason(),
        settlement.getUpdatedAt());
  }

  private OffsetDateTime now() {
    return OffsetDateTime.now(clock);
  }
}

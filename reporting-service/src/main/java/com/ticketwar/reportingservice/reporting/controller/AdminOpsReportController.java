package com.ticketwar.reportingservice.reporting.controller;

import com.ticketwar.reportingservice.common.GameStatus;
import com.ticketwar.reportingservice.reporting.dto.AdminOpsDashboardResponseDto;
import com.ticketwar.reportingservice.reporting.dto.AdminOpsReportResponseDto;
import com.ticketwar.reportingservice.reporting.dto.AdminPaymentReconciliationRequestDto;
import com.ticketwar.reportingservice.reporting.dto.AdminPaymentReconciliationResponseDto;
import com.ticketwar.reportingservice.reporting.dto.AdminSettlementActionRequestDto;
import com.ticketwar.reportingservice.reporting.dto.AdminSettlementResponseDto;
import com.ticketwar.reportingservice.reporting.dto.AdminSettlementValidationResponseDto;
import com.ticketwar.reportingservice.reporting.service.AdminOpsReportService;
import com.ticketwar.reportingservice.reporting.service.AdminPaymentReconciliationService;
import com.ticketwar.reportingservice.reporting.service.AdminSettlementService;
import jakarta.validation.Valid;
import java.time.OffsetDateTime;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/internal/reports/ops")
public class AdminOpsReportController {

  private final AdminOpsReportService adminOpsReportService;
  private final AdminSettlementService adminSettlementService;
  private final AdminPaymentReconciliationService adminPaymentReconciliationService;

  public AdminOpsReportController(
      AdminOpsReportService adminOpsReportService,
      AdminSettlementService adminSettlementService,
      AdminPaymentReconciliationService adminPaymentReconciliationService) {
    this.adminOpsReportService = adminOpsReportService;
    this.adminSettlementService = adminSettlementService;
    this.adminPaymentReconciliationService = adminPaymentReconciliationService;
  }

  @GetMapping
  public ResponseEntity<AdminOpsReportResponseDto> getReport(
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
          OffsetDateTime from,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
          OffsetDateTime to,
      @RequestParam(required = false) GameStatus status) {
    return ResponseEntity.ok(adminOpsReportService.getReport(from, to, status));
  }

  @GetMapping("/dashboard")
  public ResponseEntity<AdminOpsDashboardResponseDto> getDashboard() {
    return ResponseEntity.ok(adminOpsReportService.getDashboard());
  }

  @GetMapping("/settlements/{gameId}")
  public ResponseEntity<AdminSettlementResponseDto> getSettlement(@PathVariable Long gameId) {
    return ResponseEntity.ok(adminSettlementService.getSettlement(gameId));
  }

  @PostMapping("/settlements/{gameId}/validate")
  public ResponseEntity<AdminSettlementValidationResponseDto> validateSettlement(
      @PathVariable Long gameId) {
    return ResponseEntity.ok(adminSettlementService.validateSettlement(gameId));
  }

  @PostMapping("/settlements/{gameId}/close")
  public ResponseEntity<AdminSettlementResponseDto> closeSettlement(
      @RequestHeader(name = "X-Admin-Id", required = false) Long adminId,
      @RequestHeader(name = "X-Trace-Id", required = false) String traceId,
      @PathVariable Long gameId,
      @Valid @RequestBody(required = false) AdminSettlementActionRequestDto request) {
    return ResponseEntity.ok(
        adminSettlementService.closeSettlement(adminId, gameId, request, traceId));
  }

  @PostMapping("/settlements/{gameId}/reopen")
  public ResponseEntity<AdminSettlementResponseDto> reopenSettlement(
      @RequestHeader(name = "X-Admin-Id", required = false) Long adminId,
      @RequestHeader(name = "X-Trace-Id", required = false) String traceId,
      @PathVariable Long gameId,
      @Valid @RequestBody(required = false) AdminSettlementActionRequestDto request) {
    return ResponseEntity.ok(
        adminSettlementService.reopenSettlement(adminId, gameId, request, traceId));
  }

  @PostMapping("/reconciliation")
  public ResponseEntity<AdminPaymentReconciliationResponseDto> reconcilePayments(
      @Valid @RequestBody AdminPaymentReconciliationRequestDto request) {
    return ResponseEntity.ok(adminPaymentReconciliationService.reconcile(request));
  }
}

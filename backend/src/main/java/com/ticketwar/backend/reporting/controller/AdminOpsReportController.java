package com.ticketwar.backend.reporting.controller;

import com.ticketwar.backend.game.entity.GameStatus;
import com.ticketwar.backend.global.security.AdminAuthorizationService;
import com.ticketwar.backend.global.security.Role;
import com.ticketwar.backend.reporting.docs.AdminOpsReportApiDocs;
import com.ticketwar.backend.reporting.dto.AdminOpsDashboardResponseDto;
import com.ticketwar.backend.reporting.dto.AdminOpsReportResponseDto;
import com.ticketwar.backend.reporting.dto.AdminPaymentReconciliationRequestDto;
import com.ticketwar.backend.reporting.dto.AdminPaymentReconciliationResponseDto;
import com.ticketwar.backend.reporting.dto.AdminSettlementActionRequestDto;
import com.ticketwar.backend.reporting.dto.AdminSettlementResponseDto;
import com.ticketwar.backend.reporting.dto.AdminSettlementValidationResponseDto;
import com.ticketwar.backend.reporting.service.AdminOpsReportService;
import com.ticketwar.backend.reporting.service.AdminPaymentReconciliationService;
import com.ticketwar.backend.reporting.service.AdminSettlementService;
import jakarta.validation.Valid;
import java.time.OffsetDateTime;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin/reports/ops")
public class AdminOpsReportController implements AdminOpsReportApiDocs {

  private final AdminOpsReportService adminOpsReportService;
  private final AdminSettlementService adminSettlementService;
  private final AdminPaymentReconciliationService adminPaymentReconciliationService;
  private final AdminAuthorizationService adminAuthorizationService;

  public AdminOpsReportController(
      AdminOpsReportService adminOpsReportService,
      AdminSettlementService adminSettlementService,
      AdminPaymentReconciliationService adminPaymentReconciliationService,
      AdminAuthorizationService adminAuthorizationService) {
    this.adminOpsReportService = adminOpsReportService;
    this.adminSettlementService = adminSettlementService;
    this.adminPaymentReconciliationService = adminPaymentReconciliationService;
    this.adminAuthorizationService = adminAuthorizationService;
  }

  @GetMapping
  @Override
  public ResponseEntity<AdminOpsReportResponseDto> getReport(
      Authentication authentication,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
          OffsetDateTime from,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
          OffsetDateTime to,
      @RequestParam(required = false) GameStatus status) {
    adminAuthorizationService.requireAny(
        authentication, Role.OPS_ADMIN, Role.PAYMENT_ADMIN, Role.AUDITOR);
    return ResponseEntity.ok(adminOpsReportService.getReport(from, to, status));
  }

  @GetMapping("/dashboard")
  public ResponseEntity<AdminOpsDashboardResponseDto> getDashboard(Authentication authentication) {
    adminAuthorizationService.requireAny(
        authentication, Role.OPS_ADMIN, Role.PAYMENT_ADMIN, Role.AUDITOR);
    return ResponseEntity.ok(adminOpsReportService.getDashboard());
  }

  @GetMapping("/settlements/{gameId}")
  public ResponseEntity<AdminSettlementResponseDto> getSettlement(
      Authentication authentication, @PathVariable Long gameId) {
    adminAuthorizationService.requireAny(
        authentication, Role.OPS_ADMIN, Role.PAYMENT_ADMIN, Role.AUDITOR);
    return ResponseEntity.ok(adminSettlementService.getSettlement(gameId));
  }

  @PostMapping("/settlements/{gameId}/validate")
  public ResponseEntity<AdminSettlementValidationResponseDto> validateSettlement(
      Authentication authentication, @PathVariable Long gameId) {
    adminAuthorizationService.requireAny(authentication, Role.OPS_ADMIN, Role.PAYMENT_ADMIN);
    return ResponseEntity.ok(adminSettlementService.validateSettlement(gameId));
  }

  @PostMapping("/settlements/{gameId}/close")
  public ResponseEntity<AdminSettlementResponseDto> closeSettlement(
      @AuthenticationPrincipal Long adminId,
      Authentication authentication,
      @PathVariable Long gameId,
      @Valid @RequestBody(required = false) AdminSettlementActionRequestDto request) {
    adminAuthorizationService.requireAny(authentication, Role.PAYMENT_ADMIN);
    return ResponseEntity.ok(adminSettlementService.closeSettlement(adminId, gameId, request));
  }

  @PostMapping("/settlements/{gameId}/reopen")
  public ResponseEntity<AdminSettlementResponseDto> reopenSettlement(
      @AuthenticationPrincipal Long adminId,
      Authentication authentication,
      @PathVariable Long gameId,
      @Valid @RequestBody(required = false) AdminSettlementActionRequestDto request) {
    adminAuthorizationService.requireAny(authentication, Role.PAYMENT_ADMIN);
    return ResponseEntity.ok(adminSettlementService.reopenSettlement(adminId, gameId, request));
  }

  @PostMapping("/reconciliation")
  public ResponseEntity<AdminPaymentReconciliationResponseDto> reconcilePayments(
      Authentication authentication,
      @Valid @RequestBody AdminPaymentReconciliationRequestDto request) {
    adminAuthorizationService.requireAny(
        authentication, Role.OPS_ADMIN, Role.PAYMENT_ADMIN, Role.AUDITOR);
    return ResponseEntity.ok(adminPaymentReconciliationService.reconcile(request));
  }
}

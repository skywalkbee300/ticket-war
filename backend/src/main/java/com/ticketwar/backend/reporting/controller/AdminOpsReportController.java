package com.ticketwar.backend.reporting.controller;

import com.ticketwar.backend.game.entity.GameStatus;
import com.ticketwar.backend.global.security.AdminAuthorizationService;
import com.ticketwar.backend.global.security.Role;
import com.ticketwar.backend.reporting.docs.AdminOpsReportApiDocs;
import com.ticketwar.backend.reporting.dto.AdminOpsReportResponseDto;
import com.ticketwar.backend.reporting.service.AdminOpsReportService;
import java.time.OffsetDateTime;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin/reports/ops")
public class AdminOpsReportController implements AdminOpsReportApiDocs {

  private final AdminOpsReportService adminOpsReportService;
  private final AdminAuthorizationService adminAuthorizationService;

  public AdminOpsReportController(
      AdminOpsReportService adminOpsReportService,
      AdminAuthorizationService adminAuthorizationService) {
    this.adminOpsReportService = adminOpsReportService;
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
}

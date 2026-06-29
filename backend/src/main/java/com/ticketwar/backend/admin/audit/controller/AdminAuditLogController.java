package com.ticketwar.backend.admin.audit.controller;

import com.ticketwar.backend.admin.audit.dto.AdminAuditLogListResponseDto;
import com.ticketwar.backend.admin.audit.service.AdminAuditLogService;
import com.ticketwar.backend.global.security.AdminAuthorizationService;
import com.ticketwar.backend.global.security.Role;
import java.time.OffsetDateTime;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin/audit-logs")
public class AdminAuditLogController {

  private final AdminAuditLogService adminAuditLogService;
  private final AdminAuthorizationService adminAuthorizationService;

  public AdminAuditLogController(
      AdminAuditLogService adminAuditLogService,
      AdminAuthorizationService adminAuthorizationService) {
    this.adminAuditLogService = adminAuditLogService;
    this.adminAuthorizationService = adminAuthorizationService;
  }

  @GetMapping
  public ResponseEntity<AdminAuditLogListResponseDto> search(
      Authentication authentication,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
          OffsetDateTime from,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
          OffsetDateTime to,
      @RequestParam(required = false) String action,
      @RequestParam(required = false) String keyword,
      @RequestParam(defaultValue = "0") int page,
      @RequestParam(defaultValue = "20") int size) {
    adminAuthorizationService.requireAny(authentication, Role.AUDITOR, Role.OPS_ADMIN);
    return ResponseEntity.ok(adminAuditLogService.search(from, to, action, keyword, page, size));
  }
}

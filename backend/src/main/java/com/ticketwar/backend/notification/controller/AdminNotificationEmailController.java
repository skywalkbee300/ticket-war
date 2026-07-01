package com.ticketwar.backend.notification.controller;

import com.ticketwar.backend.global.security.AdminAuthorizationService;
import com.ticketwar.backend.global.security.Role;
import com.ticketwar.backend.notification.dto.AdminNotificationEmailFailureListResponseDto;
import com.ticketwar.backend.notification.dto.AdminNotificationEmailRetryResponseDto;
import com.ticketwar.backend.notification.service.NotificationEmailAdminService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Admin Notification Email", description = "관리자 알림 이메일 실패 조회/재시도 API")
@RestController
@RequestMapping("/api/v1/admin/notifications/emails")
public class AdminNotificationEmailController {

  private final NotificationEmailAdminService notificationEmailAdminService;
  private final AdminAuthorizationService adminAuthorizationService;

  public AdminNotificationEmailController(
      NotificationEmailAdminService notificationEmailAdminService,
      AdminAuthorizationService adminAuthorizationService) {
    this.notificationEmailAdminService = notificationEmailAdminService;
    this.adminAuthorizationService = adminAuthorizationService;
  }

  @Operation(summary = "실패/재시도 대기 이메일 알림 조회")
  @GetMapping("/failures")
  public ResponseEntity<AdminNotificationEmailFailureListResponseDto> getFailures(
      Authentication authentication, @RequestParam(defaultValue = "50") int size) {
    adminAuthorizationService.requireAny(authentication, Role.OPS_ADMIN, Role.AUDITOR);
    return ResponseEntity.ok(notificationEmailAdminService.getEmailFailures(size));
  }

  @Operation(summary = "이메일 알림 수동 재시도")
  @PostMapping("/{notificationId}/retry")
  public ResponseEntity<AdminNotificationEmailRetryResponseDto> retry(
      Authentication authentication, @PathVariable Long notificationId) {
    adminAuthorizationService.requireAny(authentication, Role.OPS_ADMIN);
    return ResponseEntity.ok(notificationEmailAdminService.retry(notificationId));
  }
}

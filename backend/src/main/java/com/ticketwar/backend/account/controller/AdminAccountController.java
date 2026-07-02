package com.ticketwar.backend.account.controller;

import com.ticketwar.backend.account.dto.AdminChangeUserRoleRequestDto;
import com.ticketwar.backend.account.dto.AdminUserItemResponseDto;
import com.ticketwar.backend.account.dto.AdminUserListResponseDto;
import com.ticketwar.backend.account.service.AdminAccountService;
import com.ticketwar.backend.global.security.AdminAuthorizationService;
import com.ticketwar.backend.global.security.Role;
import com.ticketwar.backend.user.entity.UserStatus;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin/accounts")
public class AdminAccountController {

  private final AdminAccountService adminAccountService;
  private final AdminAuthorizationService adminAuthorizationService;

  public AdminAccountController(
      AdminAccountService adminAccountService,
      AdminAuthorizationService adminAuthorizationService) {
    this.adminAccountService = adminAccountService;
    this.adminAuthorizationService = adminAuthorizationService;
  }

  @GetMapping("/users")
  public ResponseEntity<AdminUserListResponseDto> search(
      @AuthenticationPrincipal Long adminId,
      Authentication authentication,
      @RequestParam(required = false) String keyword,
      @RequestParam(required = false) Role role,
      @RequestParam(required = false) UserStatus status) {
    adminAuthorizationService.requireAny(authentication, Role.SUPER_ADMIN, Role.AUDITOR);
    String actorRole =
        adminAuthorizationService.resolveActorRole(authentication, Role.SUPER_ADMIN, Role.AUDITOR);
    return ResponseEntity.ok(adminAccountService.search(adminId, actorRole, keyword, role, status));
  }

  @PatchMapping("/users/{userId}/role")
  public ResponseEntity<AdminUserItemResponseDto> changeRole(
      @AuthenticationPrincipal Long adminId,
      Authentication authentication,
      @PathVariable Long userId,
      @Valid @RequestBody AdminChangeUserRoleRequestDto request) {
    adminAuthorizationService.requireAny(authentication, Role.SUPER_ADMIN);
    String actorRole = adminAuthorizationService.resolveActorRole(authentication, Role.SUPER_ADMIN);
    return ResponseEntity.ok(adminAccountService.changeRole(adminId, actorRole, userId, request));
  }
}

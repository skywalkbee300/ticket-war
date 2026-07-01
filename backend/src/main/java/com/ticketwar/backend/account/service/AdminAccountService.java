package com.ticketwar.backend.account.service;

import com.ticketwar.backend.account.dto.AdminChangeUserRoleRequestDto;
import com.ticketwar.backend.account.dto.AdminUserItemResponseDto;
import com.ticketwar.backend.account.dto.AdminUserListResponseDto;
import com.ticketwar.backend.account.exception.AccountErrorCode;
import com.ticketwar.backend.admin.audit.service.AdminAuditLogService;
import com.ticketwar.backend.global.exception.BusinessException;
import com.ticketwar.backend.global.security.Role;
import com.ticketwar.backend.user.entity.User;
import com.ticketwar.backend.user.entity.UserStatus;
import com.ticketwar.backend.user.repository.UserRepository;
import java.util.EnumSet;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AdminAccountService {

  private static final EnumSet<Role> ASSIGNABLE_ROLES = EnumSet.allOf(Role.class);

  private final UserRepository userRepository;
  private final AdminAuditLogService adminAuditLogService;

  public AdminAccountService(
      UserRepository userRepository, AdminAuditLogService adminAuditLogService) {
    this.userRepository = userRepository;
    this.adminAuditLogService = adminAuditLogService;
  }

  @Transactional(readOnly = true)
  public AdminUserListResponseDto search(
      Long actorId, String actorRole, String keyword, Role role, UserStatus status) {
    adminAuditLogService.record(
        actorId,
        actorRole,
        "ACCOUNT_LIST_VIEWED",
        "USER",
        "*",
        "keyword=%s, role=%s, status=%s".formatted(normalize(keyword), role, status),
        null,
        "ACCOUNT",
        "USER_DIRECTORY");
    return new AdminUserListResponseDto(
        userRepository.search(normalize(keyword), role, status).stream()
            .map(AdminUserItemResponseDto::from)
            .toList());
  }

  @Transactional
  public AdminUserItemResponseDto changeRole(
      Long actorId, String actorRole, Long targetUserId, AdminChangeUserRoleRequestDto request) {
    if (!ASSIGNABLE_ROLES.contains(request.role())) {
      throw new BusinessException(AccountErrorCode.ACCOUNT_ROLE_NOT_ASSIGNABLE);
    }
    if (actorId != null && actorId.equals(targetUserId)) {
      throw new BusinessException(AccountErrorCode.ACCOUNT_SELF_ROLE_REVOKE_FORBIDDEN);
    }
    User user =
        userRepository
            .findByIdForUpdate(targetUserId)
            .orElseThrow(() -> new BusinessException(AccountErrorCode.ACCOUNT_NOT_FOUND));
    Role previousRole = user.getRole();
    user.changeRole(request.role());
    adminAuditLogService.record(
        actorId,
        actorRole,
        "ACCOUNT_ROLE_CHANGED",
        "USER",
        String.valueOf(targetUserId),
        normalize(request.reason()) == null
            ? previousRole.name() + " -> " + request.role().name()
            : normalize(request.reason()),
        null,
        "ACCOUNT",
        request.role().name());
    return AdminUserItemResponseDto.from(user);
  }

  private static String normalize(String value) {
    if (value == null || value.isBlank()) {
      return null;
    }
    return value.trim();
  }
}

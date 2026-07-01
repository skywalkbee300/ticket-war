package com.ticketwar.backend.account.service;

import static com.ticketwar.backend.support.DomainFixtures.user;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ticketwar.backend.account.dto.AdminChangeUserRoleRequestDto;
import com.ticketwar.backend.account.exception.AccountErrorCode;
import com.ticketwar.backend.admin.audit.service.AdminAuditLogService;
import com.ticketwar.backend.global.exception.BusinessException;
import com.ticketwar.backend.global.security.Role;
import com.ticketwar.backend.user.entity.User;
import com.ticketwar.backend.user.entity.UserStatus;
import com.ticketwar.backend.user.repository.UserRepository;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class AdminAccountServiceTest {

  @Mock private UserRepository userRepository;
  @Mock private AdminAuditLogService adminAuditLogService;

  private AdminAccountService adminAccountService;

  @BeforeEach
  void setUp() {
    adminAccountService = new AdminAccountService(userRepository, adminAuditLogService);
  }

  @Test
  void search_shouldRecordAuditLog() {
    User targetUser = user(2L, "ops@example.com", "encoded", Role.OPS_ADMIN);
    when(userRepository.search("ops", Role.OPS_ADMIN, UserStatus.ACTIVE))
        .thenReturn(List.of(targetUser));

    var response =
        adminAccountService.search(1L, "SUPER_ADMIN", "ops", Role.OPS_ADMIN, UserStatus.ACTIVE);

    assertEquals(1, response.users().size());
    verify(adminAuditLogService)
        .record(
            eq(1L),
            eq("SUPER_ADMIN"),
            eq("ACCOUNT_LIST_VIEWED"),
            eq("USER"),
            eq("*"),
            any(),
            eq(null),
            eq("ACCOUNT"),
            eq("USER_DIRECTORY"));
  }

  @Test
  void changeRole_shouldRejectSelfRoleChange() {
    BusinessException exception =
        assertThrows(
            BusinessException.class,
            () ->
                adminAccountService.changeRole(
                    1L,
                    "SUPER_ADMIN",
                    1L,
                    new AdminChangeUserRoleRequestDto(Role.OPS_ADMIN, "self revoke")));

    assertEquals(AccountErrorCode.ACCOUNT_SELF_ROLE_REVOKE_FORBIDDEN, exception.getErrorCode());
  }

  @Test
  void changeRole_shouldUpdateRoleAndRecordAuditLog() {
    User targetUser = user(2L, "ops@example.com", "encoded", Role.USER);
    when(userRepository.findByIdForUpdate(2L)).thenReturn(Optional.of(targetUser));

    var response =
        adminAccountService.changeRole(
            1L, "SUPER_ADMIN", 2L, new AdminChangeUserRoleRequestDto(Role.OPS_ADMIN, "운영 담당자 지정"));

    assertEquals(Role.OPS_ADMIN, response.role());
    verify(adminAuditLogService)
        .record(
            eq(1L),
            eq("SUPER_ADMIN"),
            eq("ACCOUNT_ROLE_CHANGED"),
            eq("USER"),
            eq("2"),
            eq("운영 담당자 지정"),
            eq(null),
            eq("ACCOUNT"),
            eq("OPS_ADMIN"));
  }
}

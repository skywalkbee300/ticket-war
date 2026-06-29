package com.ticketwar.backend.global.security;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.ticketwar.backend.global.exception.BusinessException;
import com.ticketwar.backend.global.exception.CommonErrorCode;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

class AdminAuthorizationServiceTest {

  private final AdminAuthorizationService service = new AdminAuthorizationService();

  @Test
  void requireAny_shouldAllowSuperAdminForAnyAdminDomain() {
    Authentication authentication =
        new UsernamePasswordAuthenticationToken(
            1L, null, List.of(new SimpleGrantedAuthority("ROLE_SUPER_ADMIN")));

    assertDoesNotThrow(() -> service.requireAny(authentication, Role.OPS_ADMIN));
    assertDoesNotThrow(() -> service.requireAny(authentication, Role.POLICY_ADMIN));
    assertDoesNotThrow(() -> service.requireAny(authentication, Role.GATE_ADMIN));
  }

  @Test
  void requireAny_shouldDenyLegacyAdminWhenSpecificRoleIsRequired() {
    Authentication authentication =
        new UsernamePasswordAuthenticationToken(
            1L, null, List.of(new SimpleGrantedAuthority("ROLE_ADMIN")));

    BusinessException exception =
        assertThrows(
            BusinessException.class, () -> service.requireAny(authentication, Role.PAYMENT_ADMIN));

    assertEquals(CommonErrorCode.FORBIDDEN, exception.getErrorCode());
  }

  @Test
  void requireAny_shouldAllowWhenMatchingSpecificRoleExists() {
    Authentication authentication =
        new UsernamePasswordAuthenticationToken(
            2L, null, List.of(new SimpleGrantedAuthority("ROLE_POLICY_ADMIN")));

    assertDoesNotThrow(() -> service.requireAny(authentication, Role.POLICY_ADMIN));
  }

  @Test
  void requireAny_shouldThrowForbiddenWhenRoleIsNotAllowed() {
    Authentication authentication =
        new UsernamePasswordAuthenticationToken(
            3L, null, List.of(new SimpleGrantedAuthority("ROLE_OPS_ADMIN")));

    BusinessException exception =
        assertThrows(
            BusinessException.class, () -> service.requireAny(authentication, Role.GATE_ADMIN));

    assertEquals(CommonErrorCode.FORBIDDEN, exception.getErrorCode());
  }

  @Test
  void resolveActorRole_shouldPreferSuperAdminWhenPresent() {
    Authentication authentication =
        new UsernamePasswordAuthenticationToken(
            4L,
            null,
            List.of(
                new SimpleGrantedAuthority("ROLE_SUPER_ADMIN"),
                new SimpleGrantedAuthority("ROLE_OPS_ADMIN")));

    assertEquals(
        "SUPER_ADMIN",
        service.resolveActorRole(authentication, Role.PAYMENT_ADMIN, Role.OPS_ADMIN));
  }

  @Test
  void resolveActorRole_shouldReturnFirstMatchingPreferredRole() {
    Authentication authentication =
        new UsernamePasswordAuthenticationToken(
            5L, null, List.of(new SimpleGrantedAuthority("ROLE_OPS_ADMIN")));

    assertEquals(
        "OPS_ADMIN", service.resolveActorRole(authentication, Role.PAYMENT_ADMIN, Role.OPS_ADMIN));
  }
}

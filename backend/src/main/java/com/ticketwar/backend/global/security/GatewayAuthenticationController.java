package com.ticketwar.backend.global.security;

import java.util.Arrays;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class GatewayAuthenticationController {

  static final String REQUIRED_ROLES_HEADER = "X-Gateway-Required-Roles";
  static final String AUTHENTICATED_USER_ID_HEADER = "X-Authenticated-User-Id";
  static final String AUTHENTICATED_USER_ROLE_HEADER = "X-Authenticated-User-Role";

  private final AdminAuthorizationService adminAuthorizationService;

  public GatewayAuthenticationController(AdminAuthorizationService adminAuthorizationService) {
    this.adminAuthorizationService = adminAuthorizationService;
  }

  @GetMapping("/internal/gateway/auth")
  public ResponseEntity<Void> authenticate(
      @AuthenticationPrincipal Long userId,
      Authentication authentication,
      @RequestHeader(name = REQUIRED_ROLES_HEADER, required = false) String requiredRoles) {
    Role[] roles = parseRoles(requiredRoles);
    if (roles.length > 0) {
      adminAuthorizationService.requireAny(authentication, roles);
    }

    String role = resolveRole(authentication, roles);
    return ResponseEntity.noContent()
        .header(AUTHENTICATED_USER_ID_HEADER, String.valueOf(userId))
        .header(AUTHENTICATED_USER_ROLE_HEADER, role)
        .build();
  }

  private Role[] parseRoles(String requiredRoles) {
    if (requiredRoles == null || requiredRoles.isBlank()) {
      return new Role[0];
    }
    try {
      return Arrays.stream(requiredRoles.split(","))
          .map(String::trim)
          .filter(value -> !value.isBlank())
          .map(Role::valueOf)
          .distinct()
          .toArray(Role[]::new);
    } catch (IllegalArgumentException exception) {
      throw new IllegalArgumentException("Gateway requested an unknown role.", exception);
    }
  }

  private String resolveRole(Authentication authentication, Role[] requiredRoles) {
    if (requiredRoles.length > 0) {
      return Arrays.stream(requiredRoles)
          .filter(role -> hasRole(authentication, role))
          .map(Role::name)
          .findFirst()
          .orElseThrow(() -> new IllegalStateException("Verified gateway role is unavailable."));
    }
    return authentication.getAuthorities().stream()
        .map(authority -> authority.getAuthority())
        .filter(authority -> authority.startsWith("ROLE_"))
        .map(authority -> authority.substring("ROLE_".length()))
        .findFirst()
        .orElse(Role.USER.name());
  }

  private boolean hasRole(Authentication authentication, Role role) {
    String authorityName = "ROLE_" + role.name();
    return authentication.getAuthorities().stream()
        .anyMatch(authority -> authorityName.equals(authority.getAuthority()));
  }
}

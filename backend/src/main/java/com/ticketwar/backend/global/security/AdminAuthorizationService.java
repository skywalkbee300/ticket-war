package com.ticketwar.backend.global.security;

import com.ticketwar.backend.global.exception.BusinessException;
import com.ticketwar.backend.global.exception.CommonErrorCode;
import java.util.Arrays;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.stereotype.Component;

@Component
public class AdminAuthorizationService {

  private static final String AUTHORITY_PREFIX = "ROLE_";
  private static final String SUPER_ADMIN_AUTHORITY = toAuthority(Role.ADMIN);

  public void requireAny(Authentication authentication, Role... requiredRoles) {
    if (!hasAnyAuthority(authentication, requiredRoles)) {
      throw new BusinessException(CommonErrorCode.FORBIDDEN);
    }
  }

  private boolean hasAnyAuthority(Authentication authentication, Role... requiredRoles) {
    if (authentication == null || authentication.getAuthorities() == null) {
      return false;
    }

    Set<String> authorities =
        authentication.getAuthorities().stream()
            .map(GrantedAuthority::getAuthority)
            .collect(Collectors.toSet());

    if (authorities.contains(SUPER_ADMIN_AUTHORITY)) {
      return true;
    }

    if (requiredRoles == null || requiredRoles.length == 0) {
      return false;
    }

    return Arrays.stream(requiredRoles)
        .map(AdminAuthorizationService::toAuthority)
        .anyMatch(authorities::contains);
  }

  private static String toAuthority(Role role) {
    return AUTHORITY_PREFIX + role.name();
  }
}

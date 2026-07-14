package com.ticketwar.ticketservice.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

@Component
public class GatewayIdentityFilter extends OncePerRequestFilter {
  public static final String USER_ID_ATTRIBUTE = "gateway.authenticatedUserId";
  public static final String USER_ROLE_ATTRIBUTE = "gateway.authenticatedUserRole";
  private static final String PUBLIC_TICKET_API_PREFIX = "/api/v1/tickets";
  private static final String ADMIN_TICKET_API_PREFIX = "/api/v1/admin/tickets";
  private final InternalApiTokenProperties tokenProperties;

  public GatewayIdentityFilter(InternalApiTokenProperties tokenProperties) {
    this.tokenProperties = tokenProperties;
  }

  @Override
  protected boolean shouldNotFilter(HttpServletRequest request) {
    String requestUri = request.getRequestURI();
    return !matchesPrefix(requestUri, PUBLIC_TICKET_API_PREFIX)
        && !matchesPrefix(requestUri, ADMIN_TICKET_API_PREFIX);
  }

  @Override
  protected void doFilterInternal(
      HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
      throws ServletException, IOException {
    if (tokenProperties.getToken() == null || tokenProperties.getToken().isBlank()) {
      response.sendError(
          HttpStatus.SERVICE_UNAVAILABLE.value(), "Gateway token is not configured.");
      return;
    }
    if (!tokenProperties.matches(request.getHeader("X-Gateway-Service-Token"))) {
      response.sendError(HttpStatus.UNAUTHORIZED.value(), "Trusted gateway is required.");
      return;
    }
    Long userId = parseUserId(request.getHeader("X-Authenticated-User-Id"));
    String role = normalizeRole(request.getHeader("X-Authenticated-User-Role"));
    if (userId == null || role == null) {
      response.sendError(HttpStatus.UNAUTHORIZED.value(), "Verified gateway identity is required.");
      return;
    }
    request.setAttribute(USER_ID_ATTRIBUTE, userId);
    request.setAttribute(USER_ROLE_ATTRIBUTE, role);
    filterChain.doFilter(request, response);
  }

  private Long parseUserId(String value) {
    try {
      long parsed = Long.parseLong(value);
      return parsed > 0 ? parsed : null;
    } catch (RuntimeException exception) {
      return null;
    }
  }

  private String normalizeRole(String role) {
    return role == null || role.isBlank() ? null : role.trim();
  }

  private boolean matchesPrefix(String requestUri, String prefix) {
    return requestUri.equals(prefix) || requestUri.startsWith(prefix + "/");
  }
}

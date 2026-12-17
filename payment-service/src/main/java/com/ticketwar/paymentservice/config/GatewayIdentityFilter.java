package com.ticketwar.paymentservice.config;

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

  public static final String USER_ID_HEADER = "X-Authenticated-User-Id";
  public static final String USER_ROLE_HEADER = "X-Authenticated-User-Role";
  public static final String GATEWAY_TOKEN_HEADER = "X-Gateway-Service-Token";
  public static final String USER_ID_ATTRIBUTE = "gateway.authenticatedUserId";
  public static final String USER_ROLE_ATTRIBUTE = "gateway.authenticatedUserRole";
  private static final String PAYMENT_API_PREFIX = "/api/v1/payments/";
  private static final String PAYMENT_WEBHOOK_PATH = "/api/v1/payments/webhook";
  private static final String SAGA_API_PREFIX = "/api/v1/admin/msa/sagas";

  private final InternalApiTokenProperties tokenProperties;

  public GatewayIdentityFilter(InternalApiTokenProperties tokenProperties) {
    this.tokenProperties = tokenProperties;
  }

  @Override
  protected boolean shouldNotFilter(HttpServletRequest request) {
    String requestUri = request.getRequestURI();
    return PAYMENT_WEBHOOK_PATH.equals(requestUri)
        || "/api/v1/payments/toss/webhook".equals(requestUri)
        || (!requestUri.startsWith(PAYMENT_API_PREFIX) && !requestUri.startsWith(SAGA_API_PREFIX));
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
    if (!tokenProperties.matches(request.getHeader(GATEWAY_TOKEN_HEADER))) {
      response.sendError(HttpStatus.UNAUTHORIZED.value(), "Trusted gateway is required.");
      return;
    }

    Long userId = parseUserId(request.getHeader(USER_ID_HEADER));
    String role = normalizeRole(request.getHeader(USER_ROLE_HEADER));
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
}

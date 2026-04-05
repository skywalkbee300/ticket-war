package com.ticketwar.backend.traffic.filter;

import com.ticketwar.backend.global.exception.BusinessException;
import com.ticketwar.backend.traffic.config.TrafficGuardProperties;
import com.ticketwar.backend.traffic.exception.TrafficErrorCode;
import com.ticketwar.backend.traffic.service.QueueTokenService;
import com.ticketwar.backend.traffic.service.TrafficRateLimitService;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Set;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.servlet.HandlerExceptionResolver;

@Component
public class TrafficGuardFilter extends OncePerRequestFilter {

  private static final Set<String> GUARDED_PATHS =
      Set.of("/api/v1/reservations/hold", "/api/v1/payments/entry", "/api/v1/payments/entry/batch");

  private final TrafficGuardProperties properties;
  private final QueueTokenService queueTokenService;
  private final TrafficRateLimitService trafficRateLimitService;
  private final HandlerExceptionResolver handlerExceptionResolver;

  public TrafficGuardFilter(
      TrafficGuardProperties properties,
      QueueTokenService queueTokenService,
      TrafficRateLimitService trafficRateLimitService,
      HandlerExceptionResolver handlerExceptionResolver) {
    this.properties = properties;
    this.queueTokenService = queueTokenService;
    this.trafficRateLimitService = trafficRateLimitService;
    this.handlerExceptionResolver = handlerExceptionResolver;
  }

  @Override
  protected boolean shouldNotFilter(HttpServletRequest request) {
    if (!properties.isEnabled()) {
      return true;
    }
    return !"POST".equalsIgnoreCase(request.getMethod())
        || !GUARDED_PATHS.contains(request.getRequestURI());
  }

  @Override
  protected void doFilterInternal(
      HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
      throws ServletException, IOException {
    try {
      Long userId = resolveUserId();
      String pathKey = request.getRequestURI().replace('/', ':');
      trafficRateLimitService.verifyRequest(userId, resolveClientIp(request), pathKey);

      String queueToken = request.getHeader(properties.getQueueTokenHeader());
      if (queueToken == null || queueToken.isBlank()) {
        throw new BusinessException(TrafficErrorCode.QUEUE_REQUIRED);
      }
      queueTokenService.consumeToken(userId, queueToken);

      filterChain.doFilter(request, response);
    } catch (Exception exception) {
      handlerExceptionResolver.resolveException(request, response, null, exception);
    }
  }

  private Long resolveUserId() {
    Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
    if (authentication == null) {
      return null;
    }

    Object principal = authentication.getPrincipal();
    if (principal instanceof Long userId) {
      return userId;
    }
    if (principal instanceof String principalString) {
      try {
        return Long.parseLong(principalString);
      } catch (NumberFormatException ignored) {
        return null;
      }
    }
    return null;
  }

  private String resolveClientIp(HttpServletRequest request) {
    String forwarded = request.getHeader("X-Forwarded-For");
    if (forwarded != null && !forwarded.isBlank()) {
      int commaIndex = forwarded.indexOf(',');
      return commaIndex >= 0 ? forwarded.substring(0, commaIndex).trim() : forwarded.trim();
    }
    return request.getRemoteAddr();
  }
}

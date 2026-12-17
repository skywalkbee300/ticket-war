package com.ticketwar.backend.traffic.filter;

import com.ticketwar.backend.global.exception.BusinessException;
import com.ticketwar.backend.traffic.config.TrafficGuardProperties;
import com.ticketwar.backend.traffic.exception.TrafficErrorCode;
import com.ticketwar.backend.traffic.service.QueueTokenService;
import com.ticketwar.backend.traffic.service.TrafficBotProtectionService;
import com.ticketwar.backend.traffic.service.TrafficCaptchaService;
import com.ticketwar.backend.traffic.service.TrafficRateLimitService;
import com.ticketwar.backend.traffic.service.TrafficRiskAssessment;
import com.ticketwar.backend.traffic.service.TrafficRiskService;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.HashSet;
import java.util.Set;
import org.springframework.data.redis.RedisConnectionFailureException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.servlet.HandlerExceptionResolver;

@Component
public class TrafficGuardFilter extends OncePerRequestFilter {

  private static final Set<String> QUEUE_TOKEN_REQUIRED_PATHS =
      Set.of("/api/v1/reservations/hold", "/api/v1/reservations/hold/batch");
  private static final Set<String> RATE_LIMIT_ONLY_PATHS =
      Set.of("/api/v1/queue/token", "/api/v1/payments/entry", "/api/v1/payments/entry/batch");
  private static final Set<String> CAPTCHA_REQUIRED_PATHS = Set.of("/api/v1/queue/token");
  private static final Set<String> GUARDED_POST_PATHS = buildGuardedPostPaths();

  private final TrafficGuardProperties properties;
  private final QueueTokenService queueTokenService;
  private final TrafficRateLimitService trafficRateLimitService;
  private final TrafficBotProtectionService trafficBotProtectionService;
  private final TrafficCaptchaService trafficCaptchaService;
  private final TrafficRiskService trafficRiskService;
  private final HandlerExceptionResolver handlerExceptionResolver;

  public TrafficGuardFilter(
      TrafficGuardProperties properties,
      QueueTokenService queueTokenService,
      TrafficRateLimitService trafficRateLimitService,
      TrafficBotProtectionService trafficBotProtectionService,
      TrafficCaptchaService trafficCaptchaService,
      TrafficRiskService trafficRiskService,
      HandlerExceptionResolver handlerExceptionResolver) {
    this.properties = properties;
    this.queueTokenService = queueTokenService;
    this.trafficRateLimitService = trafficRateLimitService;
    this.trafficBotProtectionService = trafficBotProtectionService;
    this.trafficCaptchaService = trafficCaptchaService;
    this.trafficRiskService = trafficRiskService;
    this.handlerExceptionResolver = handlerExceptionResolver;
  }

  @Override
  protected boolean shouldNotFilter(HttpServletRequest request) {
    if (!properties.isEnabled()) {
      return true;
    }
    return !"POST".equalsIgnoreCase(request.getMethod())
        || !isGuardedPostPath(request.getRequestURI());
  }

  @Override
  protected void doFilterInternal(
      HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
      throws ServletException, IOException {
    try {
      String requestPath = request.getRequestURI();
      Long userId = resolveUserId();
      String clientIp = resolveClientIp(request);
      TrafficRiskAssessment riskAssessment =
          trafficRiskService.inspectAndRecord(
              userId, clientIp, request.getHeader("User-Agent"), requestPath);
      trafficBotProtectionService.verifyRequest(request);
      String pathKey = requestPath.replace('/', ':');
      RateLimitProfile rateLimitProfile = resolveRateLimitProfile(requestPath);
      trafficRateLimitService.verifyRequest(
          userId,
          clientIp,
          pathKey,
          rateLimitProfile.ipLimitPerMinute(),
          rateLimitProfile.userLimitPerMinute());

      if (requiresCaptcha(requestPath, riskAssessment)) {
        String captchaToken = request.getHeader(properties.getCaptchaTokenHeader());
        trafficCaptchaService.verifyToken(captchaToken, clientIp);
      }

      if (requiresQueueToken(requestPath)) {
        String queueToken = request.getHeader(properties.getQueueTokenHeader());
        if (queueToken == null || queueToken.isBlank()) {
          throw new BusinessException(TrafficErrorCode.QUEUE_REQUIRED);
        }
        queueTokenService.verifyActiveSession(userId, queueToken);
      }

      filterChain.doFilter(request, response);
    } catch (RedisConnectionFailureException exception) {
      handlerExceptionResolver.resolveException(
          request, response, null, new BusinessException(TrafficErrorCode.QUEUE_UNAVAILABLE));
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

  private boolean isGuardedPostPath(String requestPath) {
    return GUARDED_POST_PATHS.contains(requestPath);
  }

  private boolean requiresQueueToken(String requestPath) {
    return QUEUE_TOKEN_REQUIRED_PATHS.contains(requestPath);
  }

  private boolean isQueueTokenIssuePath(String requestPath) {
    return "/api/v1/queue/token".equals(requestPath);
  }

  private boolean requiresCaptcha(String requestPath, TrafficRiskAssessment riskAssessment) {
    return CAPTCHA_REQUIRED_PATHS.contains(requestPath)
        && (riskAssessment == null || riskAssessment.captchaRequired());
  }

  private RateLimitProfile resolveRateLimitProfile(String requestPath) {
    if (isQueueTokenIssuePath(requestPath)) {
      return new RateLimitProfile(
          properties.getQueueTokenIssueRateLimitPerMinuteByIp(),
          properties.getQueueTokenIssueRateLimitPerMinuteByUser());
    }
    return new RateLimitProfile(
        properties.getRateLimitPerMinuteByIp(), properties.getRateLimitPerMinuteByUser());
  }

  private static Set<String> buildGuardedPostPaths() {
    Set<String> paths = new HashSet<>(QUEUE_TOKEN_REQUIRED_PATHS);
    paths.addAll(RATE_LIMIT_ONLY_PATHS);
    return Set.copyOf(paths);
  }

  private record RateLimitProfile(int ipLimitPerMinute, int userLimitPerMinute) {}
}

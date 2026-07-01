package com.ticketwar.backend.global.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ticketwar.backend.global.config.CorsProperties;
import com.ticketwar.backend.global.exception.CommonErrorCode;
import com.ticketwar.backend.global.exception.ProblemDetails;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.net.URI;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

@Component
public class CsrfOriginGuardFilter extends OncePerRequestFilter {

  private static final Set<String> COOKIE_AUTH_PATHS =
      Set.of("/api/v1/auth/refresh", "/api/v1/auth/logout");

  private final CorsProperties corsProperties;
  private final ObjectMapper objectMapper = new ObjectMapper();

  public CsrfOriginGuardFilter(CorsProperties corsProperties) {
    this.corsProperties = corsProperties;
  }

  @Override
  protected void doFilterInternal(
      HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
      throws ServletException, IOException {
    if (!requiresOriginCheck(request) || isAllowedRequestOrigin(request)) {
      filterChain.doFilter(request, response);
      return;
    }

    response.setStatus(CommonErrorCode.FORBIDDEN.getHttpStatus().value());
    response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
    objectMapper.writeValue(
        response.getOutputStream(),
        ProblemDetails.of(
            CommonErrorCode.FORBIDDEN, request.getRequestURI(), "허용되지 않은 출처의 인증 요청입니다."));
  }

  private boolean requiresOriginCheck(HttpServletRequest request) {
    return "POST".equalsIgnoreCase(request.getMethod())
        && COOKIE_AUTH_PATHS.contains(request.getRequestURI());
  }

  private boolean isAllowedRequestOrigin(HttpServletRequest request) {
    String origin = request.getHeader(HttpHeaders.ORIGIN);
    if (origin == null || origin.isBlank()) {
      origin = request.getHeader(HttpHeaders.REFERER);
    }
    if (origin == null || origin.isBlank()) {
      return false;
    }

    String normalizedOrigin = normalizeOrigin(origin);
    return normalizedOrigin != null && allowedOrigins().contains(normalizedOrigin);
  }

  private Set<String> allowedOrigins() {
    if (corsProperties.getAllowedOrigins() == null) {
      return Set.of();
    }
    return corsProperties.getAllowedOrigins().stream()
        .map(this::normalizeOrigin)
        .filter(Objects::nonNull)
        .collect(Collectors.toUnmodifiableSet());
  }

  private String normalizeOrigin(String value) {
    if (value == null || value.isBlank()) {
      return null;
    }
    try {
      URI uri = URI.create(value);
      if (uri.getScheme() == null || uri.getHost() == null) {
        return null;
      }
      String port = uri.getPort() == -1 ? "" : ":" + uri.getPort();
      return uri.getScheme().toLowerCase(Locale.ROOT)
          + "://"
          + uri.getHost().toLowerCase(Locale.ROOT)
          + port;
    } catch (IllegalArgumentException exception) {
      return null;
    }
  }
}

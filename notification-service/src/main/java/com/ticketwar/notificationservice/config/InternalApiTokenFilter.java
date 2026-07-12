package com.ticketwar.notificationservice.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

@Component
public class InternalApiTokenFilter extends OncePerRequestFilter {

  private static final String INTERNAL_API_PREFIX = "/internal/";

  private final InternalApiTokenProperties properties;

  public InternalApiTokenFilter(InternalApiTokenProperties properties) {
    this.properties = properties;
  }

  @Override
  protected boolean shouldNotFilter(HttpServletRequest request) {
    return !request.getRequestURI().startsWith(INTERNAL_API_PREFIX);
  }

  @Override
  protected void doFilterInternal(
      HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
      throws ServletException, IOException {
    if (!properties.isEnabled()) {
      response.sendError(
          HttpStatus.SERVICE_UNAVAILABLE.value(), "Internal service token is not configured.");
      return;
    }
    String token = request.getHeader(properties.getTokenHeader());
    if (!properties.getToken().equals(token)) {
      response.sendError(HttpStatus.UNAUTHORIZED.value(), "Internal service token is required.");
      return;
    }

    filterChain.doFilter(request, response);
  }
}

package com.ticketwar.reservationservice.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

@Component
@EnableConfigurationProperties(InternalApiTokenProperties.class)
public class InternalApiTokenFilter extends OncePerRequestFilter {

  private final InternalApiTokenProperties properties;

  public InternalApiTokenFilter(InternalApiTokenProperties properties) {
    this.properties = properties;
  }

  @Override
  protected void doFilterInternal(
      HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
      throws ServletException, IOException {
    if (!request.getRequestURI().startsWith("/internal/")) {
      filterChain.doFilter(request, response);
      return;
    }
    if (!properties.hasToken()) {
      response.sendError(
          HttpStatus.SERVICE_UNAVAILABLE.value(), "Internal service token is not configured.");
      return;
    }
    String token = request.getHeader(properties.getTokenHeader());
    if (!properties.getToken().equals(token)) {
      response.sendError(HttpServletResponse.SC_UNAUTHORIZED, "Invalid internal service token.");
      return;
    }
    filterChain.doFilter(request, response);
  }
}

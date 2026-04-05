package com.ticketwar.backend.traffic.service;

import com.ticketwar.backend.global.exception.BusinessException;
import com.ticketwar.backend.traffic.config.TrafficGuardProperties;
import com.ticketwar.backend.traffic.exception.TrafficErrorCode;
import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import java.util.Locale;
import org.springframework.stereotype.Service;

@Service
public class TrafficBotProtectionService {

  private final TrafficGuardProperties properties;

  public TrafficBotProtectionService(TrafficGuardProperties properties) {
    this.properties = properties;
  }

  public void verifyRequest(HttpServletRequest request) {
    if (!properties.isBotProtectionEnabled()) {
      return;
    }

    String userAgent = request.getHeader("User-Agent");
    if (userAgent == null || userAgent.isBlank()) {
      throw new BusinessException(TrafficErrorCode.BOT_PATTERN_DETECTED);
    }

    String normalizedUserAgent = userAgent.toLowerCase(Locale.ROOT);
    List<String> blockedKeywords = properties.getBlockedUserAgentKeywords();
    if (blockedKeywords == null || blockedKeywords.isEmpty()) {
      return;
    }

    for (String keyword : blockedKeywords) {
      if (keyword == null || keyword.isBlank()) {
        continue;
      }
      if (normalizedUserAgent.contains(keyword.toLowerCase(Locale.ROOT))) {
        throw new BusinessException(TrafficErrorCode.BOT_PATTERN_DETECTED);
      }
    }
  }
}

package com.ticketwar.backend.global.security;

import com.ticketwar.backend.global.exception.BusinessException;
import com.ticketwar.backend.traffic.exception.TrafficErrorCode;
import com.ticketwar.backend.traffic.service.QueueTokenPayload;
import com.ticketwar.backend.traffic.service.QueueTokenService;
import java.util.Optional;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class GatewayReservationAccessController {

  static final String QUEUE_TOKEN_HEADER = "X-Queue-Token";
  static final String AUTHENTICATED_USER_ID_HEADER = "X-Authenticated-User-Id";
  static final String AUTHENTICATED_USER_ROLE_HEADER = "X-Authenticated-User-Role";
  static final String AUTHENTICATED_GAME_ID_HEADER = "X-Authenticated-Game-Id";

  private final QueueTokenService queueTokenService;

  public GatewayReservationAccessController(QueueTokenService queueTokenService) {
    this.queueTokenService = queueTokenService;
  }

  @GetMapping("/internal/gateway/reservation-access")
  public ResponseEntity<Void> authorize(
      @AuthenticationPrincipal Long userId,
      Authentication authentication,
      @RequestHeader(name = QUEUE_TOKEN_HEADER, required = false) String queueToken) {
    if (userId == null || queueToken == null || queueToken.isBlank()) {
      throw new BusinessException(TrafficErrorCode.QUEUE_REQUIRED);
    }
    QueueTokenPayload payload = queueTokenService.verifyActiveSession(userId, queueToken);
    return ResponseEntity.noContent()
        .header(AUTHENTICATED_USER_ID_HEADER, String.valueOf(userId))
        .header(AUTHENTICATED_USER_ROLE_HEADER, resolveRole(authentication))
        .header(AUTHENTICATED_GAME_ID_HEADER, String.valueOf(payload.gameId()))
        .build();
  }

  private String resolveRole(Authentication authentication) {
    return Optional.ofNullable(authentication).stream()
        .flatMap(value -> value.getAuthorities().stream())
        .map(authority -> authority.getAuthority())
        .filter(authority -> authority.startsWith("ROLE_"))
        .map(authority -> authority.substring("ROLE_".length()))
        .findFirst()
        .orElse(Role.USER.name());
  }
}

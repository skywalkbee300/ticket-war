package com.ticketwar.backend.global.security;

import com.ticketwar.backend.global.exception.BusinessException;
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
  private final com.ticketwar.backend.reservation.service.BookingAdmissionService admission;

  public GatewayReservationAccessController(
      QueueTokenService queueTokenService,
      com.ticketwar.backend.reservation.service.BookingAdmissionService admission) {
    this.queueTokenService = queueTokenService;
    this.admission = admission;
  }

  @GetMapping("/internal/gateway/reservation-access")
  public ResponseEntity<Void> authorize(
      @AuthenticationPrincipal Long userId,
      Authentication authentication,
      @RequestHeader(name = QUEUE_TOKEN_HEADER, required = false) String queueToken) {
    if (userId == null) {
      return ResponseEntity.status(401).build();
    }
    if (queueToken == null || queueToken.isBlank()) {
      return ResponseEntity.status(403).build();
    }
    QueueTokenPayload payload;
    try {
      payload = queueTokenService.verifyActiveSession(userId, queueToken);
      admission.validate(userId, payload.gameId());
    } catch (BusinessException exception) {
      // Nginx auth_request accepts only 2xx/401/403; a queue 429 becomes a misleading 500.
      return ResponseEntity.status(403).build();
    }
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

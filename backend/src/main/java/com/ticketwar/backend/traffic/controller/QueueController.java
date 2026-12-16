package com.ticketwar.backend.traffic.controller;

import com.ticketwar.backend.traffic.dto.QueueStatusResponseDto;
import com.ticketwar.backend.traffic.dto.QueueTokenRequestDto;
import com.ticketwar.backend.traffic.dto.QueueTokenResponseDto;
import com.ticketwar.backend.traffic.service.QueueTokenService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/queue")
public class QueueController {

  private final QueueTokenService queueTokenService;
  private final com.ticketwar.backend.reservation.service.BookingAdmissionService admission;

  public QueueController(
      QueueTokenService queueTokenService,
      com.ticketwar.backend.reservation.service.BookingAdmissionService admission) {
    this.queueTokenService = queueTokenService;
    this.admission = admission;
  }

  @PostMapping("/token")
  public ResponseEntity<QueueTokenResponseDto> issueToken(
      @AuthenticationPrincipal Long userId, @Valid @RequestBody QueueTokenRequestDto request) {
    admission.validate(userId, request.gameId());
    return ResponseEntity.ok(queueTokenService.issueToken(userId, request.gameId()));
  }

  @GetMapping("/status")
  public ResponseEntity<QueueStatusResponseDto> getStatus(@RequestParam("gameId") Long gameId) {
    return ResponseEntity.ok(queueTokenService.getStatus(gameId));
  }

  @DeleteMapping("/session")
  public ResponseEntity<Void> releaseSession(
      @AuthenticationPrincipal Long userId,
      @RequestParam("gameId") Long gameId,
      @RequestHeader(value = "X-Queue-Session", required = false) String expectedToken) {
    if (expectedToken == null) queueTokenService.releaseSession(userId, gameId);
    else queueTokenService.releaseSession(userId, gameId, expectedToken);
    return ResponseEntity.noContent().build();
  }
}

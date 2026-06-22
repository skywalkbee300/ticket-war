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
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/queue")
public class QueueController {

  private final QueueTokenService queueTokenService;

  public QueueController(QueueTokenService queueTokenService) {
    this.queueTokenService = queueTokenService;
  }

  @PostMapping("/token")
  public ResponseEntity<QueueTokenResponseDto> issueToken(
      @AuthenticationPrincipal Long userId, @Valid @RequestBody QueueTokenRequestDto request) {
    return ResponseEntity.ok(queueTokenService.issueToken(userId, request.gameId()));
  }

  @GetMapping("/status")
  public ResponseEntity<QueueStatusResponseDto> getStatus(@RequestParam("gameId") Long gameId) {
    return ResponseEntity.ok(queueTokenService.getStatus(gameId));
  }

  @DeleteMapping("/session")
  public ResponseEntity<Void> releaseSession(
      @AuthenticationPrincipal Long userId, @RequestParam("gameId") Long gameId) {
    queueTokenService.releaseSession(userId, gameId);
    return ResponseEntity.noContent().build();
  }
}

package com.ticketwar.backend.traffic.controller;

import com.ticketwar.backend.traffic.dto.QueueTokenRequestDto;
import com.ticketwar.backend.traffic.dto.QueueTokenResponseDto;
import com.ticketwar.backend.traffic.service.QueueTokenService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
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
}

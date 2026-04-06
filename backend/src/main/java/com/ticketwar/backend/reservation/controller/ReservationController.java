package com.ticketwar.backend.reservation.controller;

import com.ticketwar.backend.reservation.docs.ReservationApiDocs;
import com.ticketwar.backend.reservation.dto.HoldSeatBatchRequestDto;
import com.ticketwar.backend.reservation.dto.HoldSeatBatchResponseDto;
import com.ticketwar.backend.reservation.dto.HoldSeatRequestDto;
import com.ticketwar.backend.reservation.dto.HoldSeatResponseDto;
import com.ticketwar.backend.reservation.service.ReservationService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/reservations")
public class ReservationController implements ReservationApiDocs {

  private final ReservationService reservationService;

  public ReservationController(ReservationService reservationService) {
    this.reservationService = reservationService;
  }

  @PostMapping("/hold")
  @Override
  public ResponseEntity<HoldSeatResponseDto> hold(
      @AuthenticationPrincipal Long userId, @Valid @RequestBody HoldSeatRequestDto request) {
    return ResponseEntity.ok(reservationService.hold(userId, request));
  }

  @PostMapping("/hold/batch")
  @Override
  public ResponseEntity<HoldSeatBatchResponseDto> holdBatch(
      @AuthenticationPrincipal Long userId, @Valid @RequestBody HoldSeatBatchRequestDto request) {
    return ResponseEntity.ok(reservationService.holdBatch(userId, request));
  }

  @DeleteMapping("/{reservationId}/hold")
  @Override
  public ResponseEntity<Void> releaseHold(
      @AuthenticationPrincipal Long userId, @PathVariable Long reservationId) {
    reservationService.releaseHold(userId, reservationId);
    return ResponseEntity.status(HttpStatus.NO_CONTENT).build();
  }
}

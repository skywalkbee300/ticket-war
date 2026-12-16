package com.ticketwar.reservationservice.reservation.controller;

import com.ticketwar.reservationservice.config.GatewayIdentityFilter;
import com.ticketwar.reservationservice.reservation.dto.ReservationHoldBatchRequestDto;
import com.ticketwar.reservationservice.reservation.dto.ReservationHoldBatchResponseDto;
import com.ticketwar.reservationservice.reservation.dto.ReservationHoldRequestDto;
import com.ticketwar.reservationservice.reservation.dto.ReservationHoldResponseDto;
import com.ticketwar.reservationservice.reservation.service.ReservationHoldService;
import com.ticketwar.reservationservice.reservation.service.ReservationOperationService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/reservations")
public class PublicReservationController {

  private final ReservationOperationService reservationOperationService;
  private final ReservationHoldService reservationHoldService;

  @Autowired
  public PublicReservationController(
      ReservationOperationService reservationOperationService,
      ReservationHoldService reservationHoldService) {
    this.reservationOperationService = reservationOperationService;
    this.reservationHoldService = reservationHoldService;
  }

  public PublicReservationController(ReservationOperationService reservationOperationService) {
    this(reservationOperationService, null);
  }

  @PostMapping("/hold")
  public ReservationHoldResponseDto hold(
      @RequestAttribute(GatewayIdentityFilter.USER_ID_ATTRIBUTE) Long userId,
      @RequestHeader(name = "X-Authenticated-Game-Id", required = false) Long gatewayGameId,
      @Valid @RequestBody ReservationHoldRequestDto request) {
    return reservationHoldService.hold(userId, request, gatewayGameId);
  }

  @PostMapping("/hold/batch")
  public ReservationHoldBatchResponseDto holdBatch(
      @RequestAttribute(GatewayIdentityFilter.USER_ID_ATTRIBUTE) Long userId,
      @RequestHeader(name = "X-Authenticated-Game-Id", required = false) Long gatewayGameId,
      @Valid @RequestBody ReservationHoldBatchRequestDto request) {
    return reservationHoldService.holdBatch(userId, request, gatewayGameId);
  }

  @DeleteMapping("/{reservationId}/hold")
  public ResponseEntity<Void> releaseHold(
      @RequestAttribute(GatewayIdentityFilter.USER_ID_ATTRIBUTE) Long userId,
      @PathVariable Long reservationId,
      @RequestHeader(name = "X-Trace-Id", required = false) String traceId) {
    reservationOperationService.releaseHoldForUser(userId, reservationId, traceId);
    return ResponseEntity.noContent().build();
  }

  @GetMapping("/{reservationId}/hold")
  public ReservationHoldResponseDto getOwnedHold(
      @RequestAttribute(GatewayIdentityFilter.USER_ID_ATTRIBUTE) Long userId,
      @PathVariable Long reservationId) {
    return reservationHoldService.getOwnedHold(userId, reservationId);
  }
}

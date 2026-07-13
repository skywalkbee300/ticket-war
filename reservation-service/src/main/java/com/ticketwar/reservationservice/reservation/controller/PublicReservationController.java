package com.ticketwar.reservationservice.reservation.controller;

import com.ticketwar.reservationservice.config.GatewayIdentityFilter;
import com.ticketwar.reservationservice.reservation.service.ReservationOperationService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/reservations")
public class PublicReservationController {

  private final ReservationOperationService reservationOperationService;

  public PublicReservationController(ReservationOperationService reservationOperationService) {
    this.reservationOperationService = reservationOperationService;
  }

  @DeleteMapping("/{reservationId}/hold")
  public ResponseEntity<Void> releaseHold(
      @RequestAttribute(GatewayIdentityFilter.USER_ID_ATTRIBUTE) Long userId,
      @PathVariable Long reservationId,
      @RequestHeader(name = "X-Trace-Id", required = false) String traceId) {
    reservationOperationService.releaseHoldForUser(userId, reservationId, traceId);
    return ResponseEntity.noContent().build();
  }
}

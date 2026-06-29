package com.ticketwar.backend.reservation.controller;

import com.ticketwar.backend.global.security.AdminAuthorizationService;
import com.ticketwar.backend.global.security.Role;
import com.ticketwar.backend.reservation.docs.ReservationAdminApiDocs;
import com.ticketwar.backend.reservation.dto.AdminForceReleaseRequestDto;
import com.ticketwar.backend.reservation.dto.AdminForceReleaseResponseDto;
import com.ticketwar.backend.reservation.service.ReservationService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin/reservations")
public class ReservationAdminController implements ReservationAdminApiDocs {

  private final ReservationService reservationService;
  private final AdminAuthorizationService adminAuthorizationService;

  public ReservationAdminController(
      ReservationService reservationService, AdminAuthorizationService adminAuthorizationService) {
    this.reservationService = reservationService;
    this.adminAuthorizationService = adminAuthorizationService;
  }

  @PostMapping("/{reservationId}/force-release")
  @Override
  public ResponseEntity<AdminForceReleaseResponseDto> forceRelease(
      @AuthenticationPrincipal Long adminId,
      Authentication authentication,
      @PathVariable Long reservationId,
      @Valid @RequestBody AdminForceReleaseRequestDto request) {
    adminAuthorizationService.requireAny(authentication, Role.OPS_ADMIN, Role.PAYMENT_ADMIN);
    String actorRole =
        adminAuthorizationService.resolveActorRole(
            authentication, Role.OPS_ADMIN, Role.PAYMENT_ADMIN);
    return ResponseEntity.ok(
        reservationService.forceReleaseByAdmin(
            adminId, actorRole, reservationId, request.reason()));
  }
}

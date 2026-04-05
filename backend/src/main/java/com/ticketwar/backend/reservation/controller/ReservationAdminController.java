package com.ticketwar.backend.reservation.controller;

import com.ticketwar.backend.global.exception.BusinessException;
import com.ticketwar.backend.global.exception.CommonErrorCode;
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

  private static final String ADMIN_AUTHORITY = "ROLE_ADMIN";

  private final ReservationService reservationService;

  public ReservationAdminController(ReservationService reservationService) {
    this.reservationService = reservationService;
  }

  @PostMapping("/{reservationId}/force-release")
  @Override
  public ResponseEntity<AdminForceReleaseResponseDto> forceRelease(
      @AuthenticationPrincipal Long adminId,
      Authentication authentication,
      @PathVariable Long reservationId,
      @Valid @RequestBody AdminForceReleaseRequestDto request) {
    ensureAdminAuthority(authentication);
    return ResponseEntity.ok(
        reservationService.forceReleaseByAdmin(adminId, reservationId, request.reason()));
  }

  private void ensureAdminAuthority(Authentication authentication) {
    if (authentication == null
        || authentication.getAuthorities() == null
        || authentication.getAuthorities().stream()
            .noneMatch(authority -> ADMIN_AUTHORITY.equals(authority.getAuthority()))) {
      throw new BusinessException(CommonErrorCode.FORBIDDEN);
    }
  }
}

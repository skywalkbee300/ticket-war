package com.ticketwar.backend.reservation.controller;

import com.ticketwar.backend.global.exception.BusinessException;
import com.ticketwar.backend.global.exception.CommonErrorCode;
import com.ticketwar.backend.reservation.docs.ReservationPolicyAdminApiDocs;
import com.ticketwar.backend.reservation.dto.AdminStadiumPolicyResponseDto;
import com.ticketwar.backend.reservation.dto.AdminUpsertStadiumPolicyRequestDto;
import com.ticketwar.backend.reservation.service.ReservationPolicyService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin/reservation-policies")
public class ReservationPolicyAdminController implements ReservationPolicyAdminApiDocs {

  private static final String ADMIN_AUTHORITY = "ROLE_ADMIN";

  private final ReservationPolicyService reservationPolicyService;

  public ReservationPolicyAdminController(ReservationPolicyService reservationPolicyService) {
    this.reservationPolicyService = reservationPolicyService;
  }

  @GetMapping("/stadium")
  @Override
  public ResponseEntity<AdminStadiumPolicyResponseDto> getPolicyByStadium(
      @AuthenticationPrincipal Long adminId,
      Authentication authentication,
      @RequestParam String stadiumName) {
    ensureAdminAuthority(authentication);
    return ResponseEntity.ok(reservationPolicyService.getPolicyByStadium(stadiumName));
  }

  @PutMapping("/stadium")
  @Override
  public ResponseEntity<AdminStadiumPolicyResponseDto> upsertPolicyByStadium(
      @AuthenticationPrincipal Long adminId,
      Authentication authentication,
      @Valid @RequestBody AdminUpsertStadiumPolicyRequestDto request) {
    ensureAdminAuthority(authentication);
    return ResponseEntity.ok(reservationPolicyService.upsertPolicyByStadium(adminId, request));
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

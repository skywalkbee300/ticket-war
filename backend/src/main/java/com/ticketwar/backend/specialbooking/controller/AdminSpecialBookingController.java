package com.ticketwar.backend.specialbooking.controller;

import com.ticketwar.backend.booking.entity.BookingChannel;
import com.ticketwar.backend.global.security.AdminAuthorizationService;
import com.ticketwar.backend.global.security.Role;
import com.ticketwar.backend.reservation.entity.ReservationStatus;
import com.ticketwar.backend.specialbooking.dto.AdminSpecialBookingCancelRequestDto;
import com.ticketwar.backend.specialbooking.dto.AdminSpecialBookingCreateRequestDto;
import com.ticketwar.backend.specialbooking.dto.AdminSpecialBookingListResponseDto;
import com.ticketwar.backend.specialbooking.dto.AdminSpecialBookingResponseDto;
import com.ticketwar.backend.specialbooking.service.SpecialBookingService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin/special-bookings")
public class AdminSpecialBookingController {

  private static final Role[] READ_ROLES = {
    Role.OPS_ADMIN, Role.SEAT_ADMIN, Role.PAYMENT_ADMIN, Role.BOX_OFFICE_ADMIN, Role.AUDITOR
  };

  private final SpecialBookingService specialBookingService;
  private final AdminAuthorizationService adminAuthorizationService;

  public AdminSpecialBookingController(
      SpecialBookingService specialBookingService,
      AdminAuthorizationService adminAuthorizationService) {
    this.specialBookingService = specialBookingService;
    this.adminAuthorizationService = adminAuthorizationService;
  }

  @GetMapping
  public ResponseEntity<AdminSpecialBookingListResponseDto> getSpecialBookings(
      Authentication authentication,
      @RequestParam(required = false) Long gameId,
      @RequestParam(required = false) BookingChannel channel,
      @RequestParam(required = false) ReservationStatus status,
      @RequestParam(required = false) Long userId) {
    adminAuthorizationService.requireAny(authentication, READ_ROLES);
    return ResponseEntity.ok(
        specialBookingService.getSpecialBookings(gameId, channel, status, userId));
  }

  @GetMapping("/{reservationId}")
  public ResponseEntity<AdminSpecialBookingResponseDto> getSpecialBooking(
      Authentication authentication, @PathVariable Long reservationId) {
    adminAuthorizationService.requireAny(authentication, READ_ROLES);
    return ResponseEntity.ok(specialBookingService.getSpecialBooking(reservationId));
  }

  @PostMapping
  public ResponseEntity<AdminSpecialBookingResponseDto> createSpecialBooking(
      @AuthenticationPrincipal Long adminId,
      Authentication authentication,
      @Valid @RequestBody AdminSpecialBookingCreateRequestDto request) {
    Role[] roles = writeRolesFor(request.channel());
    adminAuthorizationService.requireAny(authentication, roles);
    String actorRole = adminAuthorizationService.resolveActorRole(authentication, roles);
    return ResponseEntity.ok(
        specialBookingService.createSpecialBooking(adminId, actorRole, request));
  }

  @PostMapping("/{reservationId}/cancel")
  public ResponseEntity<AdminSpecialBookingResponseDto> cancelSpecialBooking(
      @AuthenticationPrincipal Long adminId,
      Authentication authentication,
      @PathVariable Long reservationId,
      @Valid @RequestBody AdminSpecialBookingCancelRequestDto request) {
    adminAuthorizationService.requireAny(
        authentication,
        Role.OPS_ADMIN,
        Role.SEAT_ADMIN,
        Role.PAYMENT_ADMIN,
        Role.BOX_OFFICE_ADMIN,
        Role.POLICY_ADMIN);
    String actorRole =
        adminAuthorizationService.resolveActorRole(
            authentication,
            Role.OPS_ADMIN,
            Role.SEAT_ADMIN,
            Role.PAYMENT_ADMIN,
            Role.BOX_OFFICE_ADMIN,
            Role.POLICY_ADMIN);
    return ResponseEntity.ok(
        specialBookingService.cancelSpecialBooking(
            adminId, actorRole, reservationId, request.reason()));
  }

  private Role[] writeRolesFor(BookingChannel channel) {
    if (channel == null) {
      return new Role[] {Role.OPS_ADMIN};
    }
    return switch (channel) {
      case BOX_OFFICE -> new Role[] {Role.BOX_OFFICE_ADMIN, Role.PAYMENT_ADMIN, Role.OPS_ADMIN};
      case GROUP_BOOKING -> new Role[] {Role.PAYMENT_ADMIN, Role.OPS_ADMIN};
      case SEASON_TICKET -> new Role[] {Role.POLICY_ADMIN, Role.SEAT_ADMIN, Role.OPS_ADMIN};
      case INVITATION, ADMIN_HOLD -> new Role[] {Role.SEAT_ADMIN, Role.OPS_ADMIN};
      default -> new Role[] {Role.OPS_ADMIN};
    };
  }
}

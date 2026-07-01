package com.ticketwar.backend.groupbooking.controller;

import com.ticketwar.backend.global.security.AdminAuthorizationService;
import com.ticketwar.backend.global.security.Role;
import com.ticketwar.backend.groupbooking.dto.AdminGroupBookingActionReasonRequestDto;
import com.ticketwar.backend.groupbooking.dto.AdminGroupBookingAssignRequestDto;
import com.ticketwar.backend.groupbooking.dto.AdminGroupBookingBlockExtendRequestDto;
import com.ticketwar.backend.groupbooking.dto.AdminGroupBookingBlockRequestDto;
import com.ticketwar.backend.groupbooking.dto.AdminGroupBookingRecommendationResponseDto;
import com.ticketwar.backend.groupbooking.dto.AdminGroupBookingRejectRequestDto;
import com.ticketwar.backend.groupbooking.dto.GroupBookingListResponseDto;
import com.ticketwar.backend.groupbooking.dto.GroupBookingResponseDto;
import com.ticketwar.backend.groupbooking.entity.GroupBookingRequestStatus;
import com.ticketwar.backend.groupbooking.service.GroupBookingService;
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
@RequestMapping("/api/v1/admin/group-bookings")
public class AdminGroupBookingController {

  private static final Role[] READ_ROLES = {
    Role.OPS_ADMIN, Role.PAYMENT_ADMIN, Role.BOX_OFFICE_ADMIN, Role.AUDITOR
  };
  private static final Role[] WRITE_ROLES = {Role.OPS_ADMIN, Role.PAYMENT_ADMIN};

  private final GroupBookingService groupBookingService;
  private final AdminAuthorizationService adminAuthorizationService;

  public AdminGroupBookingController(
      GroupBookingService groupBookingService,
      AdminAuthorizationService adminAuthorizationService) {
    this.groupBookingService = groupBookingService;
    this.adminAuthorizationService = adminAuthorizationService;
  }

  @GetMapping
  public ResponseEntity<GroupBookingListResponseDto> getRequests(
      Authentication authentication,
      @RequestParam(required = false) Long gameId,
      @RequestParam(required = false) GroupBookingRequestStatus status,
      @RequestParam(required = false) Long userId) {
    adminAuthorizationService.requireAny(authentication, READ_ROLES);
    return ResponseEntity.ok(groupBookingService.getAdminRequests(gameId, status, userId));
  }

  @GetMapping("/{requestId}")
  public ResponseEntity<GroupBookingResponseDto> getRequest(
      Authentication authentication, @PathVariable Long requestId) {
    adminAuthorizationService.requireAny(authentication, READ_ROLES);
    return ResponseEntity.ok(groupBookingService.getAdminRequest(requestId));
  }

  @GetMapping("/{requestId}/recommendations")
  public ResponseEntity<AdminGroupBookingRecommendationResponseDto> recommendSeats(
      Authentication authentication, @PathVariable Long requestId) {
    adminAuthorizationService.requireAny(authentication, READ_ROLES);
    return ResponseEntity.ok(groupBookingService.recommendAdminRequest(requestId));
  }

  @PostMapping("/{requestId}/reject")
  public ResponseEntity<GroupBookingResponseDto> rejectRequest(
      @AuthenticationPrincipal Long adminId,
      Authentication authentication,
      @PathVariable Long requestId,
      @Valid @RequestBody AdminGroupBookingRejectRequestDto request) {
    adminAuthorizationService.requireAny(authentication, WRITE_ROLES);
    String actorRole = adminAuthorizationService.resolveActorRole(authentication, WRITE_ROLES);
    return ResponseEntity.ok(
        groupBookingService.rejectAdminRequest(adminId, actorRole, requestId, request.reason()));
  }

  @PostMapping("/{requestId}/assign")
  public ResponseEntity<GroupBookingResponseDto> assignRequest(
      @AuthenticationPrincipal Long adminId,
      Authentication authentication,
      @PathVariable Long requestId,
      @Valid @RequestBody AdminGroupBookingAssignRequestDto request) {
    adminAuthorizationService.requireAny(authentication, WRITE_ROLES);
    String actorRole = adminAuthorizationService.resolveActorRole(authentication, WRITE_ROLES);
    return ResponseEntity.ok(
        groupBookingService.assignAdminRequest(adminId, actorRole, requestId, request));
  }

  @PostMapping("/{requestId}/block")
  public ResponseEntity<GroupBookingResponseDto> blockRequest(
      @AuthenticationPrincipal Long adminId,
      Authentication authentication,
      @PathVariable Long requestId,
      @Valid @RequestBody AdminGroupBookingBlockRequestDto request) {
    adminAuthorizationService.requireAny(authentication, WRITE_ROLES);
    String actorRole = adminAuthorizationService.resolveActorRole(authentication, WRITE_ROLES);
    return ResponseEntity.ok(
        groupBookingService.blockAdminRequest(adminId, actorRole, requestId, request));
  }

  @PostMapping("/{requestId}/block/extend")
  public ResponseEntity<GroupBookingResponseDto> extendBlock(
      @AuthenticationPrincipal Long adminId,
      Authentication authentication,
      @PathVariable Long requestId,
      @Valid @RequestBody AdminGroupBookingBlockExtendRequestDto request) {
    adminAuthorizationService.requireAny(authentication, WRITE_ROLES);
    String actorRole = adminAuthorizationService.resolveActorRole(authentication, WRITE_ROLES);
    return ResponseEntity.ok(
        groupBookingService.extendAdminBlock(adminId, actorRole, requestId, request));
  }

  @PostMapping("/{requestId}/block/release")
  public ResponseEntity<GroupBookingResponseDto> releaseBlock(
      @AuthenticationPrincipal Long adminId,
      Authentication authentication,
      @PathVariable Long requestId,
      @Valid @RequestBody AdminGroupBookingActionReasonRequestDto request) {
    adminAuthorizationService.requireAny(authentication, WRITE_ROLES);
    String actorRole = adminAuthorizationService.resolveActorRole(authentication, WRITE_ROLES);
    return ResponseEntity.ok(
        groupBookingService.releaseAdminBlock(adminId, actorRole, requestId, request));
  }

  @PostMapping("/{requestId}/payment/confirm")
  public ResponseEntity<GroupBookingResponseDto> confirmPayment(
      @AuthenticationPrincipal Long adminId,
      Authentication authentication,
      @PathVariable Long requestId,
      @Valid @RequestBody AdminGroupBookingActionReasonRequestDto request) {
    adminAuthorizationService.requireAny(authentication, WRITE_ROLES);
    String actorRole = adminAuthorizationService.resolveActorRole(authentication, WRITE_ROLES);
    return ResponseEntity.ok(
        groupBookingService.confirmAdminPayment(adminId, actorRole, requestId, request));
  }

  @PostMapping("/payment-requests/expire")
  public ResponseEntity<Integer> expirePaymentRequests(Authentication authentication) {
    adminAuthorizationService.requireAny(authentication, WRITE_ROLES);
    return ResponseEntity.ok(groupBookingService.expireAssignedPaymentRequests());
  }
}

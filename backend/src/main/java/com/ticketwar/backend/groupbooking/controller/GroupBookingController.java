package com.ticketwar.backend.groupbooking.controller;

import com.ticketwar.backend.groupbooking.dto.GroupBookingCancelRequestDto;
import com.ticketwar.backend.groupbooking.dto.GroupBookingCreateRequestDto;
import com.ticketwar.backend.groupbooking.dto.GroupBookingListResponseDto;
import com.ticketwar.backend.groupbooking.dto.GroupBookingResponseDto;
import com.ticketwar.backend.groupbooking.service.GroupBookingService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/group-bookings")
public class GroupBookingController {

  private final GroupBookingService groupBookingService;

  public GroupBookingController(GroupBookingService groupBookingService) {
    this.groupBookingService = groupBookingService;
  }

  @PostMapping
  public ResponseEntity<GroupBookingResponseDto> createRequest(
      @AuthenticationPrincipal Long userId,
      @Valid @RequestBody GroupBookingCreateRequestDto request) {
    return ResponseEntity.ok(groupBookingService.createRequest(userId, request));
  }

  @GetMapping
  public ResponseEntity<GroupBookingListResponseDto> getMyRequests(
      @AuthenticationPrincipal Long userId) {
    return ResponseEntity.ok(groupBookingService.getMyRequests(userId));
  }

  @GetMapping("/{requestId}")
  public ResponseEntity<GroupBookingResponseDto> getMyRequest(
      @AuthenticationPrincipal Long userId, @PathVariable Long requestId) {
    return ResponseEntity.ok(groupBookingService.getMyRequest(userId, requestId));
  }

  @PostMapping("/{requestId}/cancel")
  public ResponseEntity<GroupBookingResponseDto> cancelMyRequest(
      @AuthenticationPrincipal Long userId,
      @PathVariable Long requestId,
      @Valid @RequestBody GroupBookingCancelRequestDto request) {
    return ResponseEntity.ok(
        groupBookingService.cancelMyRequest(userId, requestId, request.reason()));
  }
}

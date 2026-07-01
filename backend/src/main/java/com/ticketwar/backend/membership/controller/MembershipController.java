package com.ticketwar.backend.membership.controller;

import com.ticketwar.backend.membership.dto.MembershipPlanListResponseDto;
import com.ticketwar.backend.membership.dto.MembershipSubscribeRequestDto;
import com.ticketwar.backend.membership.dto.MembershipSubscriptionResponseDto;
import com.ticketwar.backend.membership.dto.MyMembershipListResponseDto;
import com.ticketwar.backend.membership.dto.SeasonPassPortalResponseDto;
import com.ticketwar.backend.membership.service.MembershipService;
import com.ticketwar.backend.membership.service.SeasonPassPortalService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/memberships")
public class MembershipController {

  private final MembershipService membershipService;
  private final SeasonPassPortalService seasonPassPortalService;

  public MembershipController(
      MembershipService membershipService, SeasonPassPortalService seasonPassPortalService) {
    this.membershipService = membershipService;
    this.seasonPassPortalService = seasonPassPortalService;
  }

  @GetMapping("/plans")
  public ResponseEntity<MembershipPlanListResponseDto> getPlans(
      @AuthenticationPrincipal Long userId) {
    return ResponseEntity.ok(membershipService.getPlans(userId));
  }

  @GetMapping("/me")
  public ResponseEntity<MyMembershipListResponseDto> getMyMemberships(
      @AuthenticationPrincipal Long userId) {
    return ResponseEntity.ok(membershipService.getMyMemberships(userId));
  }

  @GetMapping("/season-pass/tickets")
  public ResponseEntity<SeasonPassPortalResponseDto> getMySeasonPassPortal(
      @AuthenticationPrincipal Long userId) {
    return ResponseEntity.ok(seasonPassPortalService.getMySeasonPassPortal(userId));
  }

  @PostMapping("/subscriptions")
  public ResponseEntity<MembershipSubscriptionResponseDto> subscribe(
      @AuthenticationPrincipal Long userId,
      @Valid @RequestBody MembershipSubscribeRequestDto request) {
    return ResponseEntity.ok(membershipService.subscribe(userId, request.planCode()));
  }
}

package com.ticketwar.backend.pricing.controller;

import com.ticketwar.backend.global.security.AdminAuthorizationService;
import com.ticketwar.backend.global.security.Role;
import com.ticketwar.backend.pricing.dto.AdminBookingAccessGrantListResponseDto;
import com.ticketwar.backend.pricing.dto.AdminBookingAccessGrantRequestDto;
import com.ticketwar.backend.pricing.dto.AdminBookingAccessGrantResponseDto;
import com.ticketwar.backend.pricing.dto.AdminPricingPolicyListResponseDto;
import com.ticketwar.backend.pricing.dto.AdminPricingPolicyRequestDto;
import com.ticketwar.backend.pricing.dto.AdminPricingPolicyResponseDto;
import com.ticketwar.backend.pricing.dto.AdminPromotionCodeListResponseDto;
import com.ticketwar.backend.pricing.dto.AdminPromotionCodeRequestDto;
import com.ticketwar.backend.pricing.dto.AdminPromotionCodeResponseDto;
import com.ticketwar.backend.pricing.service.PricingAdminService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin/pricing")
public class PricingAdminController {

  private final PricingAdminService pricingAdminService;
  private final AdminAuthorizationService adminAuthorizationService;

  public PricingAdminController(
      PricingAdminService pricingAdminService,
      AdminAuthorizationService adminAuthorizationService) {
    this.pricingAdminService = pricingAdminService;
    this.adminAuthorizationService = adminAuthorizationService;
  }

  @GetMapping("/policies")
  public ResponseEntity<AdminPricingPolicyListResponseDto> getPricingPolicies(
      Authentication authentication) {
    adminAuthorizationService.requireAny(authentication, Role.POLICY_ADMIN, Role.GAME_ADMIN);
    return ResponseEntity.ok(pricingAdminService.getPricingPolicies());
  }

  @PostMapping("/policies")
  public ResponseEntity<AdminPricingPolicyResponseDto> createPricingPolicy(
      Authentication authentication, @Valid @RequestBody AdminPricingPolicyRequestDto request) {
    adminAuthorizationService.requireAny(authentication, Role.POLICY_ADMIN, Role.GAME_ADMIN);
    return ResponseEntity.ok(pricingAdminService.createPricingPolicy(request));
  }

  @PutMapping("/policies/{policyId}")
  public ResponseEntity<AdminPricingPolicyResponseDto> updatePricingPolicy(
      Authentication authentication,
      @PathVariable Long policyId,
      @Valid @RequestBody AdminPricingPolicyRequestDto request) {
    adminAuthorizationService.requireAny(authentication, Role.POLICY_ADMIN, Role.GAME_ADMIN);
    return ResponseEntity.ok(pricingAdminService.updatePricingPolicy(policyId, request));
  }

  @GetMapping("/access-grants")
  public ResponseEntity<AdminBookingAccessGrantListResponseDto> getAccessGrants(
      Authentication authentication) {
    adminAuthorizationService.requireAny(authentication, Role.POLICY_ADMIN, Role.GAME_ADMIN);
    return ResponseEntity.ok(pricingAdminService.getAccessGrants());
  }

  @PostMapping("/access-grants")
  public ResponseEntity<AdminBookingAccessGrantResponseDto> createAccessGrant(
      Authentication authentication,
      @Valid @RequestBody AdminBookingAccessGrantRequestDto request) {
    adminAuthorizationService.requireAny(authentication, Role.POLICY_ADMIN, Role.GAME_ADMIN);
    return ResponseEntity.ok(pricingAdminService.createAccessGrant(request));
  }

  @GetMapping("/promotions")
  public ResponseEntity<AdminPromotionCodeListResponseDto> getPromotionCodes(
      Authentication authentication) {
    adminAuthorizationService.requireAny(authentication, Role.POLICY_ADMIN, Role.GAME_ADMIN);
    return ResponseEntity.ok(pricingAdminService.getPromotionCodes());
  }

  @PostMapping("/promotions")
  public ResponseEntity<AdminPromotionCodeResponseDto> createPromotionCode(
      @AuthenticationPrincipal Long adminId,
      Authentication authentication,
      @Valid @RequestBody AdminPromotionCodeRequestDto request) {
    adminAuthorizationService.requireAny(authentication, Role.POLICY_ADMIN, Role.GAME_ADMIN);
    String actorRole =
        adminAuthorizationService.resolveActorRole(
            authentication, Role.POLICY_ADMIN, Role.GAME_ADMIN);
    return ResponseEntity.ok(pricingAdminService.createPromotionCode(adminId, actorRole, request));
  }

  @PutMapping("/promotions/{promotionId}")
  public ResponseEntity<AdminPromotionCodeResponseDto> updatePromotionCode(
      @AuthenticationPrincipal Long adminId,
      Authentication authentication,
      @PathVariable Long promotionId,
      @Valid @RequestBody AdminPromotionCodeRequestDto request) {
    adminAuthorizationService.requireAny(authentication, Role.POLICY_ADMIN, Role.GAME_ADMIN);
    String actorRole =
        adminAuthorizationService.resolveActorRole(
            authentication, Role.POLICY_ADMIN, Role.GAME_ADMIN);
    return ResponseEntity.ok(
        pricingAdminService.updatePromotionCode(adminId, actorRole, promotionId, request));
  }
}

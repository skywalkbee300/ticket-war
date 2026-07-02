package com.ticketwar.backend.traffic.controller;

import com.ticketwar.backend.global.security.AdminAuthorizationService;
import com.ticketwar.backend.global.security.Role;
import com.ticketwar.backend.traffic.dto.AdminTrafficBlockReleaseRequestDto;
import com.ticketwar.backend.traffic.dto.AdminTrafficBlockRuleListResponseDto;
import com.ticketwar.backend.traffic.dto.AdminTrafficBlockRuleRequestDto;
import com.ticketwar.backend.traffic.dto.AdminTrafficBlockRuleResponseDto;
import com.ticketwar.backend.traffic.service.TrafficRiskService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin/traffic")
public class TrafficAdminController {

  private final TrafficRiskService trafficRiskService;
  private final AdminAuthorizationService adminAuthorizationService;

  public TrafficAdminController(
      TrafficRiskService trafficRiskService, AdminAuthorizationService adminAuthorizationService) {
    this.trafficRiskService = trafficRiskService;
    this.adminAuthorizationService = adminAuthorizationService;
  }

  @GetMapping("/blocks")
  public ResponseEntity<AdminTrafficBlockRuleListResponseDto> getBlocks(
      Authentication authentication) {
    adminAuthorizationService.requireAny(authentication, Role.OPS_ADMIN, Role.AUDITOR);
    return ResponseEntity.ok(trafficRiskService.getBlocks());
  }

  @PostMapping("/blocks")
  public ResponseEntity<AdminTrafficBlockRuleResponseDto> createBlock(
      @AuthenticationPrincipal Long adminId,
      Authentication authentication,
      @Valid @RequestBody AdminTrafficBlockRuleRequestDto request) {
    adminAuthorizationService.requireAny(authentication, Role.OPS_ADMIN);
    String actorRole = adminAuthorizationService.resolveActorRole(authentication, Role.OPS_ADMIN);
    return ResponseEntity.ok(trafficRiskService.createBlock(adminId, actorRole, request));
  }

  @PostMapping("/blocks/{blockId}/release")
  public ResponseEntity<AdminTrafficBlockRuleResponseDto> releaseBlock(
      @AuthenticationPrincipal Long adminId,
      Authentication authentication,
      @PathVariable Long blockId,
      @Valid @RequestBody AdminTrafficBlockReleaseRequestDto request) {
    adminAuthorizationService.requireAny(authentication, Role.OPS_ADMIN);
    String actorRole = adminAuthorizationService.resolveActorRole(authentication, Role.OPS_ADMIN);
    return ResponseEntity.ok(trafficRiskService.releaseBlock(adminId, actorRole, blockId, request));
  }
}

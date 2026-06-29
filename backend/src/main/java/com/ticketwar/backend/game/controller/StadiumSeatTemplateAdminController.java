package com.ticketwar.backend.game.controller;

import com.ticketwar.backend.game.dto.AdminStadiumSeatTemplateListResponseDto;
import com.ticketwar.backend.game.dto.AdminStadiumSeatTemplateResponseDto;
import com.ticketwar.backend.game.dto.AdminStadiumSeatTemplateUpsertRequestDto;
import com.ticketwar.backend.game.service.StadiumSeatTemplateAdminService;
import com.ticketwar.backend.global.security.AdminAuthorizationService;
import com.ticketwar.backend.global.security.Role;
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
@RequestMapping("/api/v1/admin/stadium-seat-templates")
public class StadiumSeatTemplateAdminController {

  private final StadiumSeatTemplateAdminService templateAdminService;
  private final AdminAuthorizationService adminAuthorizationService;

  public StadiumSeatTemplateAdminController(
      StadiumSeatTemplateAdminService templateAdminService,
      AdminAuthorizationService adminAuthorizationService) {
    this.templateAdminService = templateAdminService;
    this.adminAuthorizationService = adminAuthorizationService;
  }

  @GetMapping
  public ResponseEntity<AdminStadiumSeatTemplateListResponseDto> getTemplates(
      @AuthenticationPrincipal Long adminId, Authentication authentication) {
    adminAuthorizationService.requireAny(authentication, Role.SEAT_ADMIN, Role.POLICY_ADMIN);
    return ResponseEntity.ok(templateAdminService.getTemplates());
  }

  @PostMapping
  public ResponseEntity<AdminStadiumSeatTemplateResponseDto> createTemplate(
      @AuthenticationPrincipal Long adminId,
      Authentication authentication,
      @Valid @RequestBody AdminStadiumSeatTemplateUpsertRequestDto request) {
    adminAuthorizationService.requireAny(authentication, Role.SEAT_ADMIN, Role.POLICY_ADMIN);
    return ResponseEntity.ok(templateAdminService.createTemplate(request));
  }

  @PutMapping("/{templateId}")
  public ResponseEntity<AdminStadiumSeatTemplateResponseDto> updateTemplate(
      @AuthenticationPrincipal Long adminId,
      Authentication authentication,
      @PathVariable Long templateId,
      @Valid @RequestBody AdminStadiumSeatTemplateUpsertRequestDto request) {
    adminAuthorizationService.requireAny(authentication, Role.SEAT_ADMIN, Role.POLICY_ADMIN);
    return ResponseEntity.ok(templateAdminService.updateTemplate(templateId, request));
  }
}

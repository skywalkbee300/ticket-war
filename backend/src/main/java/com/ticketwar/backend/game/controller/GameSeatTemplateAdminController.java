package com.ticketwar.backend.game.controller;

import com.ticketwar.backend.game.dto.AdminSeatTemplateApplyRequestDto;
import com.ticketwar.backend.game.dto.AdminSeatTemplateGenerateResponseDto;
import com.ticketwar.backend.game.dto.AdminSeatTemplatePreviewResponseDto;
import com.ticketwar.backend.game.service.StadiumSeatTemplateAdminService;
import com.ticketwar.backend.global.security.AdminAuthorizationService;
import com.ticketwar.backend.global.security.Role;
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
@RequestMapping("/api/v1/admin/games/{gameId}/seat-template")
public class GameSeatTemplateAdminController {

  private final StadiumSeatTemplateAdminService templateAdminService;
  private final AdminAuthorizationService adminAuthorizationService;

  public GameSeatTemplateAdminController(
      StadiumSeatTemplateAdminService templateAdminService,
      AdminAuthorizationService adminAuthorizationService) {
    this.templateAdminService = templateAdminService;
    this.adminAuthorizationService = adminAuthorizationService;
  }

  @PostMapping("/preview")
  public ResponseEntity<AdminSeatTemplatePreviewResponseDto> previewTemplate(
      @AuthenticationPrincipal Long adminId,
      Authentication authentication,
      @PathVariable Long gameId,
      @Valid @RequestBody AdminSeatTemplateApplyRequestDto request) {
    adminAuthorizationService.requireAny(authentication, Role.SEAT_ADMIN, Role.POLICY_ADMIN);
    return ResponseEntity.ok(templateAdminService.previewTemplate(gameId, request));
  }

  @PostMapping("/generate")
  public ResponseEntity<AdminSeatTemplateGenerateResponseDto> generateSeats(
      @AuthenticationPrincipal Long adminId,
      Authentication authentication,
      @PathVariable Long gameId,
      @Valid @RequestBody AdminSeatTemplateApplyRequestDto request) {
    adminAuthorizationService.requireAny(authentication, Role.SEAT_ADMIN, Role.POLICY_ADMIN);
    return ResponseEntity.ok(templateAdminService.generateSeats(gameId, request));
  }
}

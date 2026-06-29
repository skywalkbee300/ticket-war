package com.ticketwar.backend.game.controller;

import com.ticketwar.backend.game.dto.AdminGameCancelRequestDto;
import com.ticketwar.backend.game.dto.AdminGameListResponseDto;
import com.ticketwar.backend.game.dto.AdminGameOperationResponseDto;
import com.ticketwar.backend.game.dto.AdminGamePostponeRequestDto;
import com.ticketwar.backend.game.dto.AdminGameResponseDto;
import com.ticketwar.backend.game.dto.AdminGameUpsertRequestDto;
import com.ticketwar.backend.game.dto.AdminSeatBatchUpsertRequestDto;
import com.ticketwar.backend.game.dto.AdminSeatBatchUpsertResponseDto;
import com.ticketwar.backend.game.dto.AdminSeatGradePriceUpdateRequestDto;
import com.ticketwar.backend.game.dto.AdminSeatGradePriceUpdateResponseDto;
import com.ticketwar.backend.game.dto.AdminSeatListResponseDto;
import com.ticketwar.backend.game.service.GameAdminService;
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
@RequestMapping("/api/v1/admin/games")
public class GameAdminController {

  private final GameAdminService gameAdminService;
  private final AdminAuthorizationService adminAuthorizationService;

  public GameAdminController(
      GameAdminService gameAdminService, AdminAuthorizationService adminAuthorizationService) {
    this.gameAdminService = gameAdminService;
    this.adminAuthorizationService = adminAuthorizationService;
  }

  @GetMapping
  public ResponseEntity<AdminGameListResponseDto> getGames(
      @AuthenticationPrincipal Long adminId, Authentication authentication) {
    adminAuthorizationService.requireAny(authentication, Role.GAME_ADMIN, Role.POLICY_ADMIN);
    return ResponseEntity.ok(gameAdminService.getGames());
  }

  @PostMapping
  public ResponseEntity<AdminGameResponseDto> createGame(
      @AuthenticationPrincipal Long adminId,
      Authentication authentication,
      @Valid @RequestBody AdminGameUpsertRequestDto request) {
    adminAuthorizationService.requireAny(authentication, Role.GAME_ADMIN, Role.POLICY_ADMIN);
    return ResponseEntity.ok(gameAdminService.createGame(request));
  }

  @PutMapping("/{gameId}")
  public ResponseEntity<AdminGameResponseDto> updateGame(
      @AuthenticationPrincipal Long adminId,
      Authentication authentication,
      @PathVariable Long gameId,
      @Valid @RequestBody AdminGameUpsertRequestDto request) {
    adminAuthorizationService.requireAny(authentication, Role.GAME_ADMIN, Role.POLICY_ADMIN);
    return ResponseEntity.ok(gameAdminService.updateGame(gameId, request));
  }

  @PostMapping("/{gameId}/cancel")
  public ResponseEntity<AdminGameOperationResponseDto> cancelGame(
      @AuthenticationPrincipal Long adminId,
      Authentication authentication,
      @PathVariable Long gameId,
      @Valid @RequestBody AdminGameCancelRequestDto request) {
    adminAuthorizationService.requireAny(
        authentication, Role.GAME_ADMIN, Role.POLICY_ADMIN, Role.OPS_ADMIN);
    return ResponseEntity.ok(gameAdminService.cancelGame(adminId, gameId, request));
  }

  @PostMapping("/{gameId}/postpone")
  public ResponseEntity<AdminGameOperationResponseDto> postponeGame(
      @AuthenticationPrincipal Long adminId,
      Authentication authentication,
      @PathVariable Long gameId,
      @Valid @RequestBody AdminGamePostponeRequestDto request) {
    adminAuthorizationService.requireAny(
        authentication, Role.GAME_ADMIN, Role.POLICY_ADMIN, Role.OPS_ADMIN);
    return ResponseEntity.ok(gameAdminService.postponeGame(adminId, gameId, request));
  }

  @GetMapping("/{gameId}/seats")
  public ResponseEntity<AdminSeatListResponseDto> getSeats(
      @AuthenticationPrincipal Long adminId,
      Authentication authentication,
      @PathVariable Long gameId) {
    adminAuthorizationService.requireAny(authentication, Role.SEAT_ADMIN, Role.POLICY_ADMIN);
    return ResponseEntity.ok(gameAdminService.getSeats(gameId));
  }

  @PutMapping("/{gameId}/seats")
  public ResponseEntity<AdminSeatBatchUpsertResponseDto> upsertSeats(
      @AuthenticationPrincipal Long adminId,
      Authentication authentication,
      @PathVariable Long gameId,
      @Valid @RequestBody AdminSeatBatchUpsertRequestDto request) {
    adminAuthorizationService.requireAny(authentication, Role.SEAT_ADMIN, Role.POLICY_ADMIN);
    return ResponseEntity.ok(gameAdminService.upsertSeats(gameId, request));
  }

  @PutMapping("/{gameId}/seat-prices")
  public ResponseEntity<AdminSeatGradePriceUpdateResponseDto> updateSeatPricesByGrade(
      @AuthenticationPrincipal Long adminId,
      Authentication authentication,
      @PathVariable Long gameId,
      @Valid @RequestBody AdminSeatGradePriceUpdateRequestDto request) {
    adminAuthorizationService.requireAny(authentication, Role.SEAT_ADMIN, Role.POLICY_ADMIN);
    return ResponseEntity.ok(gameAdminService.updateSeatPriceByGrade(gameId, request));
  }
}

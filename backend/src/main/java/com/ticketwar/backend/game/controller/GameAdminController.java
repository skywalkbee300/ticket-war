package com.ticketwar.backend.game.controller;

import com.ticketwar.backend.game.dto.AdminGameListResponseDto;
import com.ticketwar.backend.game.dto.AdminGameResponseDto;
import com.ticketwar.backend.game.dto.AdminGameUpsertRequestDto;
import com.ticketwar.backend.game.dto.AdminSeatBatchUpsertRequestDto;
import com.ticketwar.backend.game.dto.AdminSeatBatchUpsertResponseDto;
import com.ticketwar.backend.game.dto.AdminSeatGradePriceUpdateRequestDto;
import com.ticketwar.backend.game.dto.AdminSeatGradePriceUpdateResponseDto;
import com.ticketwar.backend.game.dto.AdminSeatListResponseDto;
import com.ticketwar.backend.game.service.GameAdminService;
import com.ticketwar.backend.global.exception.BusinessException;
import com.ticketwar.backend.global.exception.CommonErrorCode;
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

  private static final String ADMIN_AUTHORITY = "ROLE_ADMIN";

  private final GameAdminService gameAdminService;

  public GameAdminController(GameAdminService gameAdminService) {
    this.gameAdminService = gameAdminService;
  }

  @GetMapping
  public ResponseEntity<AdminGameListResponseDto> getGames(
      @AuthenticationPrincipal Long adminId, Authentication authentication) {
    ensureAdminAuthority(authentication);
    return ResponseEntity.ok(gameAdminService.getGames());
  }

  @PostMapping
  public ResponseEntity<AdminGameResponseDto> createGame(
      @AuthenticationPrincipal Long adminId,
      Authentication authentication,
      @Valid @RequestBody AdminGameUpsertRequestDto request) {
    ensureAdminAuthority(authentication);
    return ResponseEntity.ok(gameAdminService.createGame(request));
  }

  @PutMapping("/{gameId}")
  public ResponseEntity<AdminGameResponseDto> updateGame(
      @AuthenticationPrincipal Long adminId,
      Authentication authentication,
      @PathVariable Long gameId,
      @Valid @RequestBody AdminGameUpsertRequestDto request) {
    ensureAdminAuthority(authentication);
    return ResponseEntity.ok(gameAdminService.updateGame(gameId, request));
  }

  @GetMapping("/{gameId}/seats")
  public ResponseEntity<AdminSeatListResponseDto> getSeats(
      @AuthenticationPrincipal Long adminId,
      Authentication authentication,
      @PathVariable Long gameId) {
    ensureAdminAuthority(authentication);
    return ResponseEntity.ok(gameAdminService.getSeats(gameId));
  }

  @PutMapping("/{gameId}/seats")
  public ResponseEntity<AdminSeatBatchUpsertResponseDto> upsertSeats(
      @AuthenticationPrincipal Long adminId,
      Authentication authentication,
      @PathVariable Long gameId,
      @Valid @RequestBody AdminSeatBatchUpsertRequestDto request) {
    ensureAdminAuthority(authentication);
    return ResponseEntity.ok(gameAdminService.upsertSeats(gameId, request));
  }

  @PutMapping("/{gameId}/seat-prices")
  public ResponseEntity<AdminSeatGradePriceUpdateResponseDto> updateSeatPricesByGrade(
      @AuthenticationPrincipal Long adminId,
      Authentication authentication,
      @PathVariable Long gameId,
      @Valid @RequestBody AdminSeatGradePriceUpdateRequestDto request) {
    ensureAdminAuthority(authentication);
    return ResponseEntity.ok(gameAdminService.updateSeatPriceByGrade(gameId, request));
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

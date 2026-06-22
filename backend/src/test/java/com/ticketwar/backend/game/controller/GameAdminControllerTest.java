package com.ticketwar.backend.game.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ticketwar.backend.game.dto.AdminGameCancelRequestDto;
import com.ticketwar.backend.game.dto.AdminGameListResponseDto;
import com.ticketwar.backend.game.dto.AdminGameOperationResponseDto;
import com.ticketwar.backend.game.dto.AdminGamePostponeRequestDto;
import com.ticketwar.backend.game.dto.AdminGameResponseDto;
import com.ticketwar.backend.game.dto.AdminGameUpsertRequestDto;
import com.ticketwar.backend.game.service.GameAdminService;
import com.ticketwar.backend.global.exception.BusinessException;
import com.ticketwar.backend.global.exception.CommonErrorCode;
import com.ticketwar.backend.global.security.AdminAuthorizationService;
import java.time.OffsetDateTime;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

@ExtendWith(MockitoExtension.class)
class GameAdminControllerTest {

  @Mock private GameAdminService gameAdminService;

  private GameAdminController controller;

  @BeforeEach
  void setUp() {
    controller = new GameAdminController(gameAdminService, new AdminAuthorizationService());
  }

  @Test
  void getGames_shouldReturnOk_whenAdminAuthorityPresent() {
    Long adminId = 1L;
    Authentication authentication =
        new UsernamePasswordAuthenticationToken(
            adminId, null, List.of(new SimpleGrantedAuthority("ROLE_POLICY_ADMIN")));
    AdminGameListResponseDto responseDto =
        new AdminGameListResponseDto(
            List.of(
                new AdminGameResponseDto(
                    1L,
                    "두산 베어스",
                    "LG 트윈스",
                    OffsetDateTime.parse("2026-05-01T18:30:00+09:00"),
                    "잠실 야구장")));
    when(gameAdminService.getGames()).thenReturn(responseDto);

    ResponseEntity<AdminGameListResponseDto> response =
        controller.getGames(adminId, authentication);

    assertEquals(200, response.getStatusCode().value());
    assertEquals(1, response.getBody().games().size());
    verify(gameAdminService).getGames();
  }

  @Test
  void createGame_shouldReturnOk_whenAdminAuthorityPresent() {
    Long adminId = 1L;
    Authentication authentication =
        new UsernamePasswordAuthenticationToken(
            adminId, null, List.of(new SimpleGrantedAuthority("ROLE_POLICY_ADMIN")));
    AdminGameUpsertRequestDto request =
        new AdminGameUpsertRequestDto(
            "두산 베어스", "LG 트윈스", OffsetDateTime.parse("2026-05-01T18:30:00+09:00"), "잠실 야구장");
    AdminGameResponseDto responseDto =
        new AdminGameResponseDto(
            10L, request.homeTeam(), request.awayTeam(), request.startsAt(), request.stadiumName());
    when(gameAdminService.createGame(request)).thenReturn(responseDto);

    ResponseEntity<AdminGameResponseDto> response =
        controller.createGame(adminId, authentication, request);

    assertEquals(200, response.getStatusCode().value());
    assertEquals(10L, response.getBody().gameId());
    verify(gameAdminService).createGame(request);
  }

  @Test
  void updateGame_shouldThrowForbidden_whenAdminAuthorityMissing() {
    Long userId = 2L;
    Authentication authentication =
        new UsernamePasswordAuthenticationToken(
            userId, null, List.of(new SimpleGrantedAuthority("ROLE_USER")));
    AdminGameUpsertRequestDto request =
        new AdminGameUpsertRequestDto(
            "두산 베어스", "LG 트윈스", OffsetDateTime.parse("2026-05-01T18:30:00+09:00"), "잠실 야구장");

    BusinessException exception =
        assertThrows(
            BusinessException.class,
            () -> controller.updateGame(userId, authentication, 1L, request));

    assertEquals(CommonErrorCode.FORBIDDEN, exception.getErrorCode());
    verify(gameAdminService, never()).updateGame(1L, request);
  }

  @Test
  void cancelGame_shouldReturnOperationSummary_whenOpsAuthorityPresent() {
    Long adminId = 1L;
    Long gameId = 10L;
    Authentication authentication =
        new UsernamePasswordAuthenticationToken(
            adminId, null, List.of(new SimpleGrantedAuthority("ROLE_OPS_ADMIN")));
    AdminGameCancelRequestDto request = new AdminGameCancelRequestDto("우천 취소");
    AdminGameOperationResponseDto responseDto =
        new AdminGameOperationResponseDto(
            new AdminGameResponseDto(
                gameId,
                "두산 베어스",
                "LG 트윈스",
                OffsetDateTime.parse("2026-05-01T18:30:00+09:00"),
                "잠실 야구장",
                "CANCELED",
                "우천 취소"),
            "CANCEL",
            2,
            2,
            1,
            1,
            0);
    when(gameAdminService.cancelGame(adminId, gameId, request)).thenReturn(responseDto);

    ResponseEntity<AdminGameOperationResponseDto> response =
        controller.cancelGame(adminId, authentication, gameId, request);

    assertEquals(200, response.getStatusCode().value());
    assertEquals("CANCELED", response.getBody().game().status());
    assertEquals(2, response.getBody().cancelledPaymentCount());
    verify(gameAdminService).cancelGame(adminId, gameId, request);
  }

  @Test
  void postponeGame_shouldReturnOperationSummary_whenPolicyAuthorityPresent() {
    Long adminId = 1L;
    Long gameId = 10L;
    Authentication authentication =
        new UsernamePasswordAuthenticationToken(
            adminId, null, List.of(new SimpleGrantedAuthority("ROLE_POLICY_ADMIN")));
    AdminGamePostponeRequestDto request =
        new AdminGamePostponeRequestDto(OffsetDateTime.parse("2026-05-02T18:30:00+09:00"), "우천 연기");
    AdminGameOperationResponseDto responseDto =
        new AdminGameOperationResponseDto(
            new AdminGameResponseDto(
                gameId, "두산 베어스", "LG 트윈스", request.startsAt(), "잠실 야구장", "POSTPONED", "우천 연기"),
            "POSTPONE",
            0,
            0,
            0,
            0,
            0);
    when(gameAdminService.postponeGame(adminId, gameId, request)).thenReturn(responseDto);

    ResponseEntity<AdminGameOperationResponseDto> response =
        controller.postponeGame(adminId, authentication, gameId, request);

    assertEquals(200, response.getStatusCode().value());
    assertEquals("POSTPONED", response.getBody().game().status());
    verify(gameAdminService).postponeGame(adminId, gameId, request);
  }
}

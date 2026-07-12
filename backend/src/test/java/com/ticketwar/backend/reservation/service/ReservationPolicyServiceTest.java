package com.ticketwar.backend.reservation.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ticketwar.backend.game.entity.Game;
import com.ticketwar.backend.game.repository.GameRepository;
import com.ticketwar.backend.global.exception.BusinessException;
import com.ticketwar.backend.global.exception.CommonErrorCode;
import com.ticketwar.backend.integration.reportingservice.ReportingProjectionSyncService;
import com.ticketwar.backend.reservation.config.ReservationProperties;
import com.ticketwar.backend.reservation.dto.AdminStadiumPolicyResponseDto;
import com.ticketwar.backend.reservation.dto.AdminUpsertStadiumPolicyRequestDto;
import com.ticketwar.backend.reservation.entity.StadiumReservationPolicy;
import com.ticketwar.backend.reservation.repository.StadiumReservationPolicyRepository;
import com.ticketwar.backend.support.DomainFixtures;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class ReservationPolicyServiceTest {

  @Mock private StadiumReservationPolicyRepository stadiumReservationPolicyRepository;
  @Mock private GameRepository gameRepository;
  @Mock private ReportingProjectionSyncService reportingProjectionSyncService;

  private ReservationPolicyService reservationPolicyService;

  @BeforeEach
  void setUp() {
    ReservationProperties reservationProperties = new ReservationProperties();
    reservationProperties.setMaxTicketsPerUserPerGame(2);
    reservationProperties.setOpenMinutesBeforeGame(10080);
    reservationProperties.setCloseMinutesBeforeGame(10);
    reservationProperties.setCancellationDeadlineMinutesBeforeGame(30);

    reservationPolicyService =
        new ReservationPolicyService(
            reservationProperties,
            stadiumReservationPolicyRepository,
            gameRepository,
            reportingProjectionSyncService);
  }

  @Test
  void resolveForGame_shouldReturnDefaultPolicy_whenOverrideNotExists() {
    Game game = DomainFixtures.game(1L);
    when(stadiumReservationPolicyRepository.findByStadiumNameIgnoreCase("Stadium"))
        .thenReturn(Optional.empty());

    ReservationPolicySnapshot snapshot = reservationPolicyService.resolveForGame(game);

    assertEquals(2, snapshot.maxTicketsPerUserPerGame());
    assertEquals(10080, snapshot.openMinutesBeforeGame());
    assertEquals(10, snapshot.closeMinutesBeforeGame());
    assertEquals(30, snapshot.cancellationDeadlineMinutesBeforeGame());
  }

  @Test
  void resolveForGame_shouldReturnOverridePolicy_whenOverrideExists() {
    Game game = DomainFixtures.game(1L);
    StadiumReservationPolicy policy =
        StadiumReservationPolicy.create("Stadium", 4, 20160, 15, 60, 1L);

    when(stadiumReservationPolicyRepository.findByStadiumNameIgnoreCase("Stadium"))
        .thenReturn(Optional.of(policy));

    ReservationPolicySnapshot snapshot = reservationPolicyService.resolveForGame(game);

    assertEquals(4, snapshot.maxTicketsPerUserPerGame());
    assertEquals(20160, snapshot.openMinutesBeforeGame());
    assertEquals(15, snapshot.closeMinutesBeforeGame());
    assertEquals(60, snapshot.cancellationDeadlineMinutesBeforeGame());
  }

  @Test
  void getPolicyByStadium_shouldReturnDefaultPolicy_whenOverrideNotExists() {
    when(gameRepository.existsByStadiumNameIgnoreCase("잠실 야구장")).thenReturn(true);
    when(stadiumReservationPolicyRepository.findByStadiumNameIgnoreCase("잠실 야구장"))
        .thenReturn(Optional.empty());

    AdminStadiumPolicyResponseDto response = reservationPolicyService.getPolicyByStadium("잠실 야구장");

    assertEquals("잠실 야구장", response.stadiumName());
    assertEquals("DEFAULT", response.policySource());
    assertEquals(2, response.maxTicketsPerUserPerGame());
  }

  @Test
  void upsertPolicyByStadium_shouldCreateOverride_whenPolicyNotExists() {
    Long adminId = 1L;
    AdminUpsertStadiumPolicyRequestDto request =
        new AdminUpsertStadiumPolicyRequestDto("잠실 야구장", 3, 20160, 20, 40);

    when(gameRepository.existsByStadiumNameIgnoreCase("잠실 야구장")).thenReturn(true);
    when(stadiumReservationPolicyRepository.findByStadiumNameIgnoreCase("잠실 야구장"))
        .thenReturn(Optional.empty());
    when(stadiumReservationPolicyRepository.save(org.mockito.ArgumentMatchers.any()))
        .thenAnswer(invocation -> invocation.getArgument(0));
    Game game =
        Game.create(
            "두산", "LG", java.time.OffsetDateTime.parse("2026-07-20T18:30:00+09:00"), "잠실 야구장");
    when(gameRepository.findAllByStadiumNameIgnoreCase("잠실 야구장")).thenReturn(List.of(game));

    AdminStadiumPolicyResponseDto response =
        reservationPolicyService.upsertPolicyByStadium(adminId, request);

    assertEquals("STADIUM_OVERRIDE", response.policySource());
    assertEquals(3, response.maxTicketsPerUserPerGame());
    assertEquals(20160, response.openMinutesBeforeGame());
    assertEquals(20, response.closeMinutesBeforeGame());
    assertEquals(40, response.cancellationDeadlineMinutesBeforeGame());
    assertEquals(adminId, response.updatedBy());
    verify(reportingProjectionSyncService).syncGameAfterCommit(game);
  }

  @Test
  void upsertPolicyByStadium_shouldThrowInvalidRequest_whenWindowIsInvalid() {
    Long adminId = 1L;
    AdminUpsertStadiumPolicyRequestDto request =
        new AdminUpsertStadiumPolicyRequestDto("잠실 야구장", 3, 10, 10, 40);

    when(gameRepository.existsByStadiumNameIgnoreCase("잠실 야구장")).thenReturn(true);

    BusinessException exception =
        assertThrows(
            BusinessException.class,
            () -> reservationPolicyService.upsertPolicyByStadium(adminId, request));

    assertEquals(CommonErrorCode.INVALID_REQUEST, exception.getErrorCode());
  }

  @Test
  void upsertPolicyByStadium_shouldThrowNotFound_whenStadiumNotExists() {
    Long adminId = 1L;
    AdminUpsertStadiumPolicyRequestDto request =
        new AdminUpsertStadiumPolicyRequestDto("없는 구장", 3, 20160, 20, 40);

    when(gameRepository.existsByStadiumNameIgnoreCase("없는 구장")).thenReturn(false);

    BusinessException exception =
        assertThrows(
            BusinessException.class,
            () -> reservationPolicyService.upsertPolicyByStadium(adminId, request));

    assertEquals(CommonErrorCode.NOT_FOUND, exception.getErrorCode());
    verify(gameRepository).existsByStadiumNameIgnoreCase("없는 구장");
  }
}

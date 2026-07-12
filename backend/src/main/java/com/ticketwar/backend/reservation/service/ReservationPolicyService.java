package com.ticketwar.backend.reservation.service;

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
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ReservationPolicyService {

  private static final String POLICY_SOURCE_DEFAULT = "DEFAULT";
  private static final String POLICY_SOURCE_STADIUM_OVERRIDE = "STADIUM_OVERRIDE";

  private final ReservationProperties reservationProperties;
  private final StadiumReservationPolicyRepository stadiumReservationPolicyRepository;
  private final GameRepository gameRepository;
  private final ReportingProjectionSyncService reportingProjectionSyncService;

  public ReservationPolicyService(
      ReservationProperties reservationProperties,
      StadiumReservationPolicyRepository stadiumReservationPolicyRepository,
      GameRepository gameRepository,
      ReportingProjectionSyncService reportingProjectionSyncService) {
    this.reservationProperties = reservationProperties;
    this.stadiumReservationPolicyRepository = stadiumReservationPolicyRepository;
    this.gameRepository = gameRepository;
    this.reportingProjectionSyncService = reportingProjectionSyncService;
  }

  @Transactional(readOnly = true)
  public ReservationPolicySnapshot resolveForGame(Game game) {
    if (game == null || game.getStadiumName() == null || game.getStadiumName().isBlank()) {
      return defaultPolicy();
    }
    return stadiumReservationPolicyRepository
        .findByStadiumNameIgnoreCase(game.getStadiumName().trim())
        .map(this::toSnapshot)
        .orElseGet(this::defaultPolicy);
  }

  @Transactional(readOnly = true)
  public AdminStadiumPolicyResponseDto getPolicyByStadium(String stadiumName) {
    String normalizedStadiumName = normalizeAndValidateStadiumName(stadiumName);
    return stadiumReservationPolicyRepository
        .findByStadiumNameIgnoreCase(normalizedStadiumName)
        .map(policy -> toResponse(policy, POLICY_SOURCE_STADIUM_OVERRIDE))
        .orElseGet(() -> toDefaultResponse(normalizedStadiumName));
  }

  @Transactional
  public AdminStadiumPolicyResponseDto upsertPolicyByStadium(
      Long adminId, AdminUpsertStadiumPolicyRequestDto request) {
    if (adminId == null) {
      throw new BusinessException(CommonErrorCode.UNAUTHORIZED);
    }
    String normalizedStadiumName = normalizeAndValidateStadiumName(request.stadiumName());
    validateWindowPolicy(
        request.openMinutesBeforeGame(),
        request.closeMinutesBeforeGame(),
        request.cancellationDeadlineMinutesBeforeGame());

    StadiumReservationPolicy policy =
        stadiumReservationPolicyRepository
            .findByStadiumNameIgnoreCase(normalizedStadiumName)
            .map(
                existing -> {
                  existing.update(
                      request.maxTicketsPerUserPerGame(),
                      request.openMinutesBeforeGame(),
                      request.closeMinutesBeforeGame(),
                      request.cancellationDeadlineMinutesBeforeGame(),
                      adminId);
                  return existing;
                })
            .orElseGet(
                () ->
                    StadiumReservationPolicy.create(
                        normalizedStadiumName,
                        request.maxTicketsPerUserPerGame(),
                        request.openMinutesBeforeGame(),
                        request.closeMinutesBeforeGame(),
                        request.cancellationDeadlineMinutesBeforeGame(),
                        adminId));

    StadiumReservationPolicy saved = stadiumReservationPolicyRepository.save(policy);
    gameRepository.findAllByStadiumNameIgnoreCase(saved.getStadiumName()).stream()
        .forEach(reportingProjectionSyncService::syncGameAfterCommit);
    return toResponse(saved, POLICY_SOURCE_STADIUM_OVERRIDE);
  }

  private ReservationPolicySnapshot toSnapshot(StadiumReservationPolicy policy) {
    return new ReservationPolicySnapshot(
        policy.getMaxTicketsPerUserPerGame(),
        policy.getOpenMinutesBeforeGame(),
        policy.getCloseMinutesBeforeGame(),
        policy.getCancellationDeadlineMinutesBeforeGame());
  }

  private ReservationPolicySnapshot defaultPolicy() {
    return new ReservationPolicySnapshot(
        reservationProperties.getMaxTicketsPerUserPerGame(),
        reservationProperties.getOpenMinutesBeforeGame(),
        reservationProperties.getCloseMinutesBeforeGame(),
        reservationProperties.getCancellationDeadlineMinutesBeforeGame());
  }

  private AdminStadiumPolicyResponseDto toDefaultResponse(String stadiumName) {
    ReservationPolicySnapshot snapshot = defaultPolicy();
    return new AdminStadiumPolicyResponseDto(
        stadiumName,
        snapshot.maxTicketsPerUserPerGame(),
        snapshot.openMinutesBeforeGame(),
        snapshot.closeMinutesBeforeGame(),
        snapshot.cancellationDeadlineMinutesBeforeGame(),
        POLICY_SOURCE_DEFAULT,
        null,
        null);
  }

  private AdminStadiumPolicyResponseDto toResponse(StadiumReservationPolicy policy, String source) {
    return new AdminStadiumPolicyResponseDto(
        policy.getStadiumName(),
        policy.getMaxTicketsPerUserPerGame(),
        policy.getOpenMinutesBeforeGame(),
        policy.getCloseMinutesBeforeGame(),
        policy.getCancellationDeadlineMinutesBeforeGame(),
        source,
        policy.getUpdatedBy(),
        policy.getUpdatedAt());
  }

  private String normalizeAndValidateStadiumName(String stadiumName) {
    if (stadiumName == null || stadiumName.isBlank()) {
      throw new BusinessException(CommonErrorCode.INVALID_REQUEST, "경기장 이름은 필수입니다.");
    }
    String normalized = stadiumName.trim();
    if (!gameRepository.existsByStadiumNameIgnoreCase(normalized)) {
      throw new BusinessException(CommonErrorCode.NOT_FOUND, "등록된 경기장 정보를 찾을 수 없습니다.");
    }
    return normalized;
  }

  private void validateWindowPolicy(
      long openMinutesBeforeGame,
      long closeMinutesBeforeGame,
      long cancellationDeadlineMinutesBeforeGame) {
    if (openMinutesBeforeGame <= closeMinutesBeforeGame) {
      throw new BusinessException(CommonErrorCode.INVALID_REQUEST, "예매 오픈 시점은 예매 마감 시점보다 앞서야 합니다.");
    }
    if (cancellationDeadlineMinutesBeforeGame < 0) {
      throw new BusinessException(CommonErrorCode.INVALID_REQUEST, "취소 마감 시점은 음수일 수 없습니다.");
    }
  }
}

package com.ticketwar.backend.game.service;

import com.ticketwar.backend.game.dto.AdminSeatResponseDto;
import com.ticketwar.backend.game.dto.AdminSeatTemplateApplyRequestDto;
import com.ticketwar.backend.game.dto.AdminSeatTemplateGenerateResponseDto;
import com.ticketwar.backend.game.dto.AdminSeatTemplatePreviewResponseDto;
import com.ticketwar.backend.game.dto.AdminStadiumSeatTemplateListResponseDto;
import com.ticketwar.backend.game.dto.AdminStadiumSeatTemplateResponseDto;
import com.ticketwar.backend.game.dto.AdminStadiumSeatTemplateRuleRequestDto;
import com.ticketwar.backend.game.dto.AdminStadiumSeatTemplateRuleResponseDto;
import com.ticketwar.backend.game.dto.AdminStadiumSeatTemplateUpsertRequestDto;
import com.ticketwar.backend.game.entity.Game;
import com.ticketwar.backend.game.entity.Seat;
import com.ticketwar.backend.game.entity.SeatStatus;
import com.ticketwar.backend.game.entity.StadiumSeatTemplate;
import com.ticketwar.backend.game.entity.StadiumSeatTemplateRule;
import com.ticketwar.backend.game.exception.GameErrorCode;
import com.ticketwar.backend.game.repository.GameRepository;
import com.ticketwar.backend.game.repository.SeatRepository;
import com.ticketwar.backend.game.repository.StadiumSeatTemplateRepository;
import com.ticketwar.backend.global.cache.OpsCacheNames;
import com.ticketwar.backend.global.exception.BusinessException;
import com.ticketwar.backend.integration.reportingservice.ReportingProjectionSyncService;
import com.ticketwar.backend.reservation.entity.ReservationStatus;
import com.ticketwar.backend.reservation.repository.ReservationRepository;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class StadiumSeatTemplateAdminService {

  private static final List<ReservationStatus> SEAT_GENERATION_BLOCK_STATUSES =
      List.of(
          ReservationStatus.HOLDING,
          ReservationStatus.PAYMENT_PENDING,
          ReservationStatus.CONFIRMED);

  private final StadiumSeatTemplateRepository templateRepository;
  private final GameRepository gameRepository;
  private final SeatRepository seatRepository;
  private final ReservationRepository reservationRepository;
  private final ReportingProjectionSyncService reportingProjectionSyncService;

  public StadiumSeatTemplateAdminService(
      StadiumSeatTemplateRepository templateRepository,
      GameRepository gameRepository,
      SeatRepository seatRepository,
      ReservationRepository reservationRepository,
      ReportingProjectionSyncService reportingProjectionSyncService) {
    this.templateRepository = templateRepository;
    this.gameRepository = gameRepository;
    this.seatRepository = seatRepository;
    this.reservationRepository = reservationRepository;
    this.reportingProjectionSyncService = reportingProjectionSyncService;
  }

  @Transactional(readOnly = true)
  @Cacheable(cacheNames = OpsCacheNames.STADIUM_SEAT_TEMPLATES)
  public AdminStadiumSeatTemplateListResponseDto getTemplates() {
    return new AdminStadiumSeatTemplateListResponseDto(
        templateRepository.findAllByOrderByStadiumNameAscNameAsc().stream()
            .map(this::toTemplateResponse)
            .toList());
  }

  @CacheEvict(cacheNames = OpsCacheNames.STADIUM_SEAT_TEMPLATES, allEntries = true)
  public AdminStadiumSeatTemplateResponseDto createTemplate(
      AdminStadiumSeatTemplateUpsertRequestDto request) {
    String name = normalizeRequired(request.name());
    if (templateRepository.existsByNameIgnoreCase(name)) {
      throw new BusinessException(
          GameErrorCode.STADIUM_SEAT_TEMPLATE_INVALID_RULE, "이미 같은 이름의 좌석 템플릿이 있습니다.");
    }

    StadiumSeatTemplate template =
        StadiumSeatTemplate.create(
            name,
            normalizeRequired(request.stadiumName()),
            normalizeOptional(request.description()),
            request.active() == null || request.active());
    template.replaceRules(toRules(request.rules()));
    validateRules(template.getRules());

    return toTemplateResponse(templateRepository.save(template));
  }

  @CacheEvict(cacheNames = OpsCacheNames.STADIUM_SEAT_TEMPLATES, allEntries = true)
  public AdminStadiumSeatTemplateResponseDto updateTemplate(
      Long templateId, AdminStadiumSeatTemplateUpsertRequestDto request) {
    StadiumSeatTemplate template = getTemplate(templateId);
    String name = normalizeRequired(request.name());
    templateRepository
        .findByNameIgnoreCase(name)
        .filter(existing -> !existing.getId().equals(templateId))
        .ifPresent(
            existing -> {
              throw new BusinessException(
                  GameErrorCode.STADIUM_SEAT_TEMPLATE_INVALID_RULE, "이미 같은 이름의 좌석 템플릿이 있습니다.");
            });

    template.update(
        name,
        normalizeRequired(request.stadiumName()),
        normalizeOptional(request.description()),
        request.active() == null || request.active());
    template.replaceRules(toRules(request.rules()));
    validateRules(template.getRules());

    return toTemplateResponse(template);
  }

  @Transactional(readOnly = true)
  public AdminSeatTemplatePreviewResponseDto previewTemplate(
      Long gameId, AdminSeatTemplateApplyRequestDto request) {
    getGame(gameId);
    StadiumSeatTemplate template = getTemplate(request.templateId());
    validateRules(template.getRules());
    String blockedReason = findGenerationBlockedReason(gameId, template);

    return new AdminSeatTemplatePreviewResponseDto(
        gameId,
        template.getId(),
        template.getName(),
        totalSeatCount(template.getRules()),
        blockedReason != null,
        blockedReason,
        template.getRules().stream().map(this::toRuleResponse).toList());
  }

  public AdminSeatTemplateGenerateResponseDto generateSeats(
      Long gameId, AdminSeatTemplateApplyRequestDto request) {
    Game game = getGame(gameId);
    StadiumSeatTemplate template = getTemplate(request.templateId());
    if (!template.isActive()) {
      throw new BusinessException(GameErrorCode.STADIUM_SEAT_TEMPLATE_INACTIVE);
    }
    validateRules(template.getRules());
    ensureGenerationAllowed(gameId);

    List<Seat> generatedSeats = new ArrayList<>();
    for (StadiumSeatTemplateRule rule : template.getRules()) {
      for (int row = rule.getRowStart(); row <= rule.getRowEnd(); row++) {
        for (int seatNumber = rule.getSeatStart(); seatNumber <= rule.getSeatEnd(); seatNumber++) {
          generatedSeats.add(
              Seat.create(
                  game,
                  rule.getSection(),
                  formatTemplateRowLabel(row),
                  seatNumber,
                  rule.getGrade(),
                  rule.getPrice(),
                  SeatStatus.AVAILABLE));
        }
      }
    }

    try {
      seatRepository.saveAllAndFlush(generatedSeats);
    } catch (DataIntegrityViolationException exception) {
      throw new BusinessException(
          GameErrorCode.GAME_SEATS_ALREADY_EXISTS, "이미 좌석이 생성 중이거나 존재하는 경기입니다.");
    }
    List<Seat> persistedSeats =
        seatRepository.findAllByGameIdOrderBySectionAscRowLabelAscSeatNumberAsc(gameId);
    reportingProjectionSyncService.syncGameAfterCommit(game);
    reportingProjectionSyncService.syncSeatsAfterCommit(persistedSeats);
    List<AdminSeatResponseDto> seats = persistedSeats.stream().map(this::toSeatResponse).toList();

    return new AdminSeatTemplateGenerateResponseDto(
        gameId, template.getId(), generatedSeats.size(), seats);
  }

  private void ensureGenerationAllowed(Long gameId) {
    if (seatRepository.existsByGameId(gameId)) {
      throw new BusinessException(GameErrorCode.GAME_SEATS_ALREADY_EXISTS);
    }
    if (reservationRepository.existsByGameIdAndStatuses(gameId, SEAT_GENERATION_BLOCK_STATUSES)) {
      throw new BusinessException(GameErrorCode.GAME_SEAT_TEMPLATE_GENERATION_BLOCKED);
    }
  }

  private String findGenerationBlockedReason(Long gameId, StadiumSeatTemplate template) {
    if (!template.isActive()) {
      return "비활성 좌석 템플릿은 적용할 수 없습니다.";
    }
    if (seatRepository.existsByGameId(gameId)) {
      return "이미 좌석이 존재합니다.";
    }
    if (reservationRepository.existsByGameIdAndStatuses(gameId, SEAT_GENERATION_BLOCK_STATUSES)) {
      return "예약/Hold/결제 이력이 있어 좌석 생성이 차단됩니다.";
    }
    return null;
  }

  private Game getGame(Long gameId) {
    return gameRepository
        .findById(gameId)
        .orElseThrow(() -> new BusinessException(GameErrorCode.GAME_NOT_FOUND));
  }

  private StadiumSeatTemplate getTemplate(Long templateId) {
    return templateRepository
        .findById(templateId)
        .orElseThrow(() -> new BusinessException(GameErrorCode.STADIUM_SEAT_TEMPLATE_NOT_FOUND));
  }

  private List<StadiumSeatTemplateRule> toRules(
      List<AdminStadiumSeatTemplateRuleRequestDto> ruleRequests) {
    return ruleRequests.stream()
        .map(
            rule ->
                StadiumSeatTemplateRule.create(
                    normalizeRequired(rule.section()),
                    rule.rowStart(),
                    rule.rowEnd(),
                    rule.seatStart(),
                    rule.seatEnd(),
                    rule.grade(),
                    rule.price()))
        .toList();
  }

  private void validateRules(List<StadiumSeatTemplateRule> rules) {
    if (rules == null || rules.isEmpty()) {
      throw new BusinessException(
          GameErrorCode.STADIUM_SEAT_TEMPLATE_INVALID_RULE, "좌석 템플릿 규칙은 1개 이상 필요합니다.");
    }

    Set<String> generatedSeatKeys = new HashSet<>();
    for (StadiumSeatTemplateRule rule : rules) {
      if (rule.getRowEnd() < rule.getRowStart()
          || rule.getSeatEnd() < rule.getSeatStart()
          || rule.getPrice() <= 0) {
        throw new BusinessException(GameErrorCode.STADIUM_SEAT_TEMPLATE_INVALID_RULE);
      }

      for (int row = rule.getRowStart(); row <= rule.getRowEnd(); row++) {
        for (int seatNumber = rule.getSeatStart(); seatNumber <= rule.getSeatEnd(); seatNumber++) {
          String key = rule.getSection() + ":" + row + ":" + seatNumber;
          if (!generatedSeatKeys.add(key)) {
            throw new BusinessException(
                GameErrorCode.STADIUM_SEAT_TEMPLATE_INVALID_RULE, "좌석 템플릿 규칙 간 생성 좌석이 중복됩니다.");
          }
        }
      }
    }
  }

  private int totalSeatCount(List<StadiumSeatTemplateRule> rules) {
    return rules.stream().mapToInt(StadiumSeatTemplateRule::seatCount).sum();
  }

  private AdminStadiumSeatTemplateResponseDto toTemplateResponse(StadiumSeatTemplate template) {
    return new AdminStadiumSeatTemplateResponseDto(
        template.getId(),
        template.getName(),
        template.getStadiumName(),
        template.getDescription(),
        template.isActive(),
        totalSeatCount(template.getRules()),
        template.getRules().stream().map(this::toRuleResponse).toList());
  }

  private AdminStadiumSeatTemplateRuleResponseDto toRuleResponse(StadiumSeatTemplateRule rule) {
    return new AdminStadiumSeatTemplateRuleResponseDto(
        rule.getId(),
        rule.getSection(),
        rule.getRowStart(),
        rule.getRowEnd(),
        rule.getSeatStart(),
        rule.getSeatEnd(),
        rule.getGrade().name(),
        rule.getPrice(),
        rule.seatCount());
  }

  private AdminSeatResponseDto toSeatResponse(Seat seat) {
    return new AdminSeatResponseDto(
        seat.getId(),
        seat.getSection(),
        seat.getRowLabel(),
        seat.getSeatNumber(),
        seat.getGrade().name(),
        seat.getPrice(),
        seat.getStatus().name());
  }

  private String formatTemplateRowLabel(int row) {
    if (row >= 1 && row <= 26) {
      return String.valueOf((char) ('A' + row - 1));
    }
    return String.valueOf(row);
  }

  private String normalizeRequired(String value) {
    if (value == null || value.isBlank()) {
      throw new BusinessException(GameErrorCode.STADIUM_SEAT_TEMPLATE_INVALID_RULE);
    }
    return value.trim();
  }

  private String normalizeOptional(String value) {
    if (value == null || value.isBlank()) {
      return null;
    }
    return value.trim();
  }
}

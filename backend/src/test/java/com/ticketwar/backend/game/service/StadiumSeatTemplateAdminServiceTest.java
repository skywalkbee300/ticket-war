package com.ticketwar.backend.game.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ticketwar.backend.game.dto.AdminSeatTemplateApplyRequestDto;
import com.ticketwar.backend.game.dto.AdminStadiumSeatTemplateRuleRequestDto;
import com.ticketwar.backend.game.dto.AdminStadiumSeatTemplateUpsertRequestDto;
import com.ticketwar.backend.game.entity.Game;
import com.ticketwar.backend.game.entity.Seat;
import com.ticketwar.backend.game.entity.SeatGrade;
import com.ticketwar.backend.game.entity.SeatStatus;
import com.ticketwar.backend.game.entity.StadiumSeatTemplate;
import com.ticketwar.backend.game.entity.StadiumSeatTemplateRule;
import com.ticketwar.backend.game.exception.GameErrorCode;
import com.ticketwar.backend.game.repository.GameRepository;
import com.ticketwar.backend.game.repository.SeatRepository;
import com.ticketwar.backend.game.repository.StadiumSeatTemplateRepository;
import com.ticketwar.backend.global.exception.BusinessException;
import com.ticketwar.backend.integration.reportingservice.ReportingProjectionSyncService;
import com.ticketwar.backend.reservation.repository.ReservationRepository;
import com.ticketwar.backend.support.DomainFixtures;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class StadiumSeatTemplateAdminServiceTest {

  @Mock private StadiumSeatTemplateRepository templateRepository;
  @Mock private GameRepository gameRepository;
  @Mock private SeatRepository seatRepository;
  @Mock private ReservationRepository reservationRepository;
  @Mock private ReportingProjectionSyncService reportingProjectionSyncService;

  private StadiumSeatTemplateAdminService service;

  @BeforeEach
  void setUp() {
    service =
        new StadiumSeatTemplateAdminService(
            templateRepository,
            gameRepository,
            seatRepository,
            reservationRepository,
            reportingProjectionSyncService);
  }

  @Test
  void createTemplate_shouldPersistRulesAndReturnTotalSeatCount() {
    when(templateRepository.existsByNameIgnoreCase("잠실 기본 좌석")).thenReturn(false);
    when(templateRepository.save(any(StadiumSeatTemplate.class)))
        .thenAnswer(
            invocation -> {
              StadiumSeatTemplate template = invocation.getArgument(0);
              ReflectionTestUtils.setField(template, "id", 10L);
              return template;
            });

    var response = service.createTemplate(templateRequest());

    assertEquals(10L, response.templateId());
    assertEquals("잠실 기본 좌석", response.name());
    assertEquals(20, response.totalSeatCount());
    assertEquals(1, response.rules().size());
    verify(templateRepository).save(any(StadiumSeatTemplate.class));
  }

  @Test
  void createTemplate_shouldThrowWhenGeneratedSeatsOverlap() {
    AdminStadiumSeatTemplateUpsertRequestDto request =
        new AdminStadiumSeatTemplateUpsertRequestDto(
            "중복 템플릿",
            "잠실 야구장",
            null,
            true,
            List.of(
                new AdminStadiumSeatTemplateRuleRequestDto("1루", 1, 1, 1, 2, SeatGrade.R, 120000),
                new AdminStadiumSeatTemplateRuleRequestDto("1루", 1, 1, 2, 3, SeatGrade.S, 90000)));

    BusinessException exception =
        assertThrows(BusinessException.class, () -> service.createTemplate(request));

    assertEquals(GameErrorCode.STADIUM_SEAT_TEMPLATE_INVALID_RULE, exception.getErrorCode());
    verify(templateRepository, never()).save(any());
  }

  @Test
  void previewTemplate_shouldReturnBlockedReasonWhenSeatsAlreadyExist() {
    Long gameId = 1L;
    StadiumSeatTemplate template = template(3L, true);
    when(gameRepository.findById(gameId)).thenReturn(Optional.of(DomainFixtures.game(gameId)));
    when(templateRepository.findById(3L)).thenReturn(Optional.of(template));
    when(seatRepository.existsByGameId(gameId)).thenReturn(true);

    var response = service.previewTemplate(gameId, new AdminSeatTemplateApplyRequestDto(3L));

    assertTrue(response.blocked());
    assertEquals("이미 좌석이 존재합니다.", response.blockedReason());
    assertEquals(20, response.totalSeatCount());
  }

  @Test
  void previewTemplate_shouldReturnBlockedReasonWhenTemplateIsInactive() {
    Long gameId = 1L;
    when(gameRepository.findById(gameId)).thenReturn(Optional.of(DomainFixtures.game(gameId)));
    when(templateRepository.findById(3L)).thenReturn(Optional.of(template(3L, false)));

    var response = service.previewTemplate(gameId, new AdminSeatTemplateApplyRequestDto(3L));

    assertTrue(response.blocked());
    assertEquals("비활성 좌석 템플릿은 적용할 수 없습니다.", response.blockedReason());
  }

  @Test
  void generateSeats_shouldCreateSeatsFromTemplateRules() {
    Long gameId = 1L;
    Game game = DomainFixtures.game(gameId);
    StadiumSeatTemplate template = template(3L, true);
    AtomicReference<List<Seat>> savedSeats = new AtomicReference<>(List.of());

    when(gameRepository.findById(gameId)).thenReturn(Optional.of(game));
    when(templateRepository.findById(3L)).thenReturn(Optional.of(template));
    when(seatRepository.existsByGameId(gameId)).thenReturn(false);
    when(reservationRepository.existsByGameIdAndStatuses(any(), anyList())).thenReturn(false);
    when(seatRepository.saveAllAndFlush(anyList()))
        .thenAnswer(
            invocation -> {
              List<Seat> seats = new ArrayList<>(invocation.getArgument(0));
              for (int index = 0; index < seats.size(); index++) {
                ReflectionTestUtils.setField(seats.get(index), "id", (long) index + 1);
              }
              savedSeats.set(seats);
              return seats;
            });
    when(seatRepository.findAllByGameIdOrderBySectionAscRowLabelAscSeatNumberAsc(gameId))
        .thenAnswer(invocation -> savedSeats.get());

    var response = service.generateSeats(gameId, new AdminSeatTemplateApplyRequestDto(3L));

    assertEquals(20, response.createdCount());
    assertEquals(20, response.seats().size());
    assertEquals("1루", response.seats().get(0).section());
    assertEquals("A", response.seats().get(0).rowLabel());
    assertEquals(SeatStatus.AVAILABLE.name(), response.seats().get(0).status());
    verify(seatRepository).saveAllAndFlush(anyList());
  }

  @Test
  void generateSeats_shouldMapDuplicateSeatConstraintToBusinessException() {
    Long gameId = 1L;
    when(gameRepository.findById(gameId)).thenReturn(Optional.of(DomainFixtures.game(gameId)));
    when(templateRepository.findById(3L)).thenReturn(Optional.of(template(3L, true)));
    when(seatRepository.existsByGameId(gameId)).thenReturn(false);
    when(reservationRepository.existsByGameIdAndStatuses(any(), anyList())).thenReturn(false);
    when(seatRepository.saveAllAndFlush(anyList()))
        .thenThrow(new DataIntegrityViolationException("duplicate key"));

    BusinessException exception =
        assertThrows(
            BusinessException.class,
            () -> service.generateSeats(gameId, new AdminSeatTemplateApplyRequestDto(3L)));

    assertEquals(GameErrorCode.GAME_SEATS_ALREADY_EXISTS, exception.getErrorCode());
  }

  @Test
  void generateSeats_shouldThrowWhenTemplateIsInactive() {
    Long gameId = 1L;
    when(gameRepository.findById(gameId)).thenReturn(Optional.of(DomainFixtures.game(gameId)));
    when(templateRepository.findById(3L)).thenReturn(Optional.of(template(3L, false)));

    BusinessException exception =
        assertThrows(
            BusinessException.class,
            () -> service.generateSeats(gameId, new AdminSeatTemplateApplyRequestDto(3L)));

    assertEquals(GameErrorCode.STADIUM_SEAT_TEMPLATE_INACTIVE, exception.getErrorCode());
    verify(seatRepository, never()).saveAllAndFlush(anyList());
  }

  @Test
  void generateSeats_shouldThrowWhenGameAlreadyHasSeats() {
    Long gameId = 1L;
    when(gameRepository.findById(gameId)).thenReturn(Optional.of(DomainFixtures.game(gameId)));
    when(templateRepository.findById(3L)).thenReturn(Optional.of(template(3L, true)));
    when(seatRepository.existsByGameId(gameId)).thenReturn(true);

    BusinessException exception =
        assertThrows(
            BusinessException.class,
            () -> service.generateSeats(gameId, new AdminSeatTemplateApplyRequestDto(3L)));

    assertEquals(GameErrorCode.GAME_SEATS_ALREADY_EXISTS, exception.getErrorCode());
    verify(seatRepository, never()).saveAllAndFlush(anyList());
  }

  private AdminStadiumSeatTemplateUpsertRequestDto templateRequest() {
    return new AdminStadiumSeatTemplateUpsertRequestDto(
        "잠실 기본 좌석",
        "잠실 야구장",
        "MVP용 템플릿",
        true,
        List.of(
            new AdminStadiumSeatTemplateRuleRequestDto("1루", 1, 2, 1, 10, SeatGrade.R, 120000)));
  }

  private StadiumSeatTemplate template(Long id, boolean active) {
    StadiumSeatTemplate template =
        StadiumSeatTemplate.create("잠실 기본 좌석", "잠실 야구장", "MVP용 템플릿", active);
    ReflectionTestUtils.setField(template, "id", id);
    template.addRule(StadiumSeatTemplateRule.create("1루", 1, 2, 1, 10, SeatGrade.R, 120000));
    return template;
  }
}

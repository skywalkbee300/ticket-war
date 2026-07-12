package com.ticketwar.backend.bookingops.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ticketwar.backend.admin.audit.service.AdminAuditLogService;
import com.ticketwar.backend.bookingops.dto.AdminApprovalDecisionRequestDto;
import com.ticketwar.backend.bookingops.dto.AdminApprovalRequestDto;
import com.ticketwar.backend.bookingops.dto.AdminBookingCalendarUpdateRequestDto;
import com.ticketwar.backend.bookingops.dto.AdminBookingOpsContentRequestDto;
import com.ticketwar.backend.bookingops.dto.AdminBookingOpsNoticeRequestDto;
import com.ticketwar.backend.bookingops.dto.AdminCsvPreviewRequestDto;
import com.ticketwar.backend.bookingops.entity.BookingOpsApprovalRequest;
import com.ticketwar.backend.bookingops.entity.BookingOpsApprovalRequestType;
import com.ticketwar.backend.bookingops.entity.BookingOpsContent;
import com.ticketwar.backend.bookingops.entity.BookingOpsCsvJob;
import com.ticketwar.backend.bookingops.entity.BookingOpsNotice;
import com.ticketwar.backend.bookingops.entity.BookingOpsNoticeTargetScreen;
import com.ticketwar.backend.bookingops.repository.BookingOpsApprovalRequestRepository;
import com.ticketwar.backend.bookingops.repository.BookingOpsContentRepository;
import com.ticketwar.backend.bookingops.repository.BookingOpsCsvJobRepository;
import com.ticketwar.backend.bookingops.repository.BookingOpsNoticeRepository;
import com.ticketwar.backend.game.entity.Game;
import com.ticketwar.backend.game.entity.Seat;
import com.ticketwar.backend.game.repository.GameRepository;
import com.ticketwar.backend.game.repository.SeatRepository;
import com.ticketwar.backend.global.exception.BusinessException;
import com.ticketwar.backend.integration.reportingservice.ReportingProjectionSyncService;
import com.ticketwar.backend.pricing.repository.BookingAccessGrantRepository;
import com.ticketwar.backend.pricing.repository.PricingPolicyRepository;
import com.ticketwar.backend.reservation.service.ReservationPolicyService;
import com.ticketwar.backend.reservation.service.ReservationPolicySnapshot;
import com.ticketwar.backend.user.repository.UserRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class BookingOpsGovernanceServiceTest {

  private static final Clock CLOCK =
      Clock.fixed(Instant.parse("2026-07-01T03:00:00Z"), ZoneId.of("Asia/Seoul"));

  @Mock private GameRepository gameRepository;
  @Mock private SeatRepository seatRepository;
  @Mock private ReservationPolicyService reservationPolicyService;
  @Mock private BookingOpsNoticeRepository noticeRepository;
  @Mock private BookingOpsContentRepository contentRepository;
  @Mock private BookingOpsApprovalRequestRepository approvalRequestRepository;
  @Mock private BookingOpsCsvJobRepository csvJobRepository;
  @Mock private PricingPolicyRepository pricingPolicyRepository;
  @Mock private BookingAccessGrantRepository bookingAccessGrantRepository;
  @Mock private UserRepository userRepository;
  @Mock private AdminAuditLogService adminAuditLogService;
  @Mock private ReportingProjectionSyncService reportingProjectionSyncService;

  private BookingOpsGovernanceService service;

  @BeforeEach
  void setUp() {
    service =
        new BookingOpsGovernanceService(
            gameRepository,
            seatRepository,
            reservationPolicyService,
            noticeRepository,
            contentRepository,
            approvalRequestRepository,
            csvJobRepository,
            pricingPolicyRepository,
            bookingAccessGrantRepository,
            userRepository,
            adminAuditLogService,
            reportingProjectionSyncService,
            CLOCK);
  }

  @Test
  void getBookingCalendar_shouldCalculateOpenWindowsFromPolicy() {
    Game game =
        Game.create("두산", "LG", OffsetDateTime.parse("2026-07-10T18:30:00+09:00"), "잠실 야구장");
    ReflectionTestUtils.setField(game, "id", 10L);
    when(gameRepository.findAllByOrderByStartsAtAsc()).thenReturn(List.of(game));
    when(reservationPolicyService.resolveForGame(game))
        .thenReturn(new ReservationPolicySnapshot(2, 10080, 10, 30));

    var response = service.getBookingCalendar();

    assertEquals(1, response.games().size());
    var item = response.games().get(0);
    assertEquals(10L, item.gameId());
    assertEquals(OffsetDateTime.parse("2026-07-03T18:30:00+09:00"), item.generalOpenAt());
    assertEquals(OffsetDateTime.parse("2026-07-02T18:30:00+09:00"), item.presaleOpenAt());
    assertEquals(OffsetDateTime.parse("2026-07-01T18:30:00+09:00"), item.earlyPresaleOpenAt());
    assertEquals("SCHEDULED", item.openStatus());
  }

  @Test
  void updateBookingSchedule_shouldUpdateGameAndWriteAuditLog() {
    Game game =
        Game.create("두산", "LG", OffsetDateTime.parse("2026-07-10T18:30:00+09:00"), "잠실 야구장");
    ReflectionTestUtils.setField(game, "id", 10L);
    when(gameRepository.findById(10L)).thenReturn(Optional.of(game));
    when(reservationPolicyService.resolveForGame(game))
        .thenReturn(new ReservationPolicySnapshot(2, 10080, 10, 30));

    var response =
        service.updateBookingSchedule(
            1L,
            "GAME_ADMIN",
            10L,
            new AdminBookingCalendarUpdateRequestDto(
                OffsetDateTime.parse("2026-07-11T18:30:00+09:00"), "우천 일정 조정"));

    assertEquals(OffsetDateTime.parse("2026-07-11T18:30:00+09:00"), response.gameStartsAt());
    verify(adminAuditLogService)
        .record(
            eq(1L),
            eq("GAME_ADMIN"),
            eq("BOOKING_OPEN_SCHEDULE_UPDATED"),
            eq("GAME"),
            eq("10"),
            eq("우천 일정 조정"),
            eq(null),
            eq("GAME"),
            eq("10"));
    verify(reportingProjectionSyncService).syncGameAfterCommit(game);
  }

  @Test
  void createNotice_shouldPersistNoticeAndAuditLog() {
    var request =
        new AdminBookingOpsNoticeRequestDto(
            "우천 지연",
            "경기 시작이 지연됩니다.",
            "HOME",
            10,
            OffsetDateTime.parse("2026-07-01T10:00:00+09:00"),
            OffsetDateTime.parse("2026-07-02T10:00:00+09:00"),
            true);
    when(noticeRepository.save(any(BookingOpsNotice.class)))
        .thenAnswer(
            invocation -> {
              BookingOpsNotice notice = invocation.getArgument(0);
              ReflectionTestUtils.setField(notice, "id", 5L);
              return notice;
            });

    var response = service.createNotice(1L, "OPS_ADMIN", request);

    assertEquals(5L, response.noticeId());
    assertEquals("HOME", response.targetScreen());
    verify(adminAuditLogService)
        .record(
            eq(1L),
            eq("OPS_ADMIN"),
            eq("BOOKING_OPS_NOTICE_CREATED"),
            eq("NOTICE"),
            eq("5"),
            eq("우천 지연"),
            eq(null),
            eq("SCREEN"),
            eq("HOME"));
  }

  @Test
  void createNotice_shouldRejectInvalidPeriod() {
    var request =
        new AdminBookingOpsNoticeRequestDto(
            "장애",
            "결제 장애",
            "PAYMENT",
            1,
            OffsetDateTime.parse("2026-07-02T10:00:00+09:00"),
            OffsetDateTime.parse("2026-07-01T10:00:00+09:00"),
            true);

    assertThrows(BusinessException.class, () -> service.createNotice(1L, "OPS_ADMIN", request));
  }

  @Test
  void createContent_shouldPersistContentAndAuditLog() {
    var request =
        new AdminBookingOpsContentRequestDto(
            "SEAT_SECTION_GUIDE",
            "first-base",
            "1루 응원석 안내",
            "홈팀 응원 열기가 큰 구역입니다.",
            "https://example.com/view.jpg",
            "SEAT",
            20,
            true);
    when(contentRepository.save(any(BookingOpsContent.class)))
        .thenAnswer(
            invocation -> {
              BookingOpsContent content = invocation.getArgument(0);
              ReflectionTestUtils.setField(content, "id", 13L);
              return content;
            });

    var response = service.createContent(1L, "SEAT_ADMIN", request);

    assertEquals(13L, response.contentId());
    assertEquals("SEAT_SECTION_GUIDE", response.contentType());
    verify(adminAuditLogService)
        .record(
            eq(1L),
            eq("SEAT_ADMIN"),
            eq("BOOKING_OPS_CONTENT_CREATED"),
            eq("CONTENT"),
            eq("13"),
            eq("1루 응원석 안내"),
            eq(null),
            eq("SEAT_SECTION_GUIDE"),
            eq("first-base"));
  }

  @Test
  void getActiveNotices_shouldIncludeGlobalAndTargetScreen() {
    BookingOpsNotice notice =
        BookingOpsNotice.create(
            "긴급",
            "예매 장애 안내",
            BookingOpsNoticeTargetScreen.GLOBAL,
            100,
            OffsetDateTime.parse("2026-07-01T00:00:00+09:00"),
            OffsetDateTime.parse("2026-07-02T00:00:00+09:00"),
            true,
            1L,
            OffsetDateTime.parse("2026-07-01T00:00:00+09:00"));
    ReflectionTestUtils.setField(notice, "id", 9L);
    when(noticeRepository
            .findAllByActiveTrueAndTargetScreenInAndStartsAtLessThanEqualAndEndsAtGreaterThanEqualOrderByPriorityDescIdDesc(
                eq(List.of(BookingOpsNoticeTargetScreen.GLOBAL, BookingOpsNoticeTargetScreen.SEAT)),
                any(),
                any()))
        .thenReturn(List.of(notice));

    var response = service.getActiveNotices("SEAT");

    assertEquals(1, response.notices().size());
    assertEquals("GLOBAL", response.notices().get(0).targetScreen());
  }

  @Test
  void approvalFlow_shouldApproveAndApply() {
    BookingOpsApprovalRequest approval =
        BookingOpsApprovalRequest.create(
            BookingOpsApprovalRequestType.PRICING_CHANGE,
            "policy-1",
            "가격 변경",
            "{\"price\":10000}",
            "시즌 가격",
            1L,
            OffsetDateTime.parse("2026-07-01T12:00:00+09:00"));
    ReflectionTestUtils.setField(approval, "id", 30L);
    when(approvalRequestRepository.findById(30L)).thenReturn(Optional.of(approval));

    var approved =
        service.approve(2L, "POLICY_ADMIN", 30L, new AdminApprovalDecisionRequestDto("운영 승인"));
    var applied = service.apply(2L, "POLICY_ADMIN", 30L);

    assertEquals("APPROVED", approved.status());
    assertEquals("APPLIED", applied.status());
    verify(adminAuditLogService)
        .record(
            eq(2L),
            eq("POLICY_ADMIN"),
            eq("BOOKING_OPS_APPROVAL_APPLIED"),
            eq("APPROVAL"),
            eq("30"),
            eq("가격 변경"),
            eq(null),
            eq("PRICING_CHANGE"),
            eq("policy-1"));
  }

  @Test
  void createApprovalRequest_shouldPersistRequestedApproval() {
    var request =
        new AdminApprovalRequestDto(
            "SEAT_STATUS_CHANGE", "seat-1", "시즌권석 전환", "{\"seatId\":1}", "연간권 배정");
    when(approvalRequestRepository.save(any(BookingOpsApprovalRequest.class)))
        .thenAnswer(
            invocation -> {
              BookingOpsApprovalRequest approval = invocation.getArgument(0);
              ReflectionTestUtils.setField(approval, "id", 50L);
              return approval;
            });

    var response = service.createApprovalRequest(1L, "SEAT_ADMIN", request);

    assertEquals(50L, response.approvalId());
    assertEquals("REQUESTED", response.status());
  }

  @Test
  void previewCsv_shouldPersistFailureReportForInvalidRows() {
    var request =
        new AdminCsvPreviewRequestDto(
            "SEATS",
            "seats.csv",
            """
            gameId,section,rowLabel,seatNumber,grade,price
            10,1루,A,1,R,120000
            10,1루,,2,R,120000
            """);
    ArgumentCaptor<BookingOpsCsvJob> captor = ArgumentCaptor.forClass(BookingOpsCsvJob.class);
    when(csvJobRepository.save(any(BookingOpsCsvJob.class)))
        .thenAnswer(
            invocation -> {
              BookingOpsCsvJob job = invocation.getArgument(0);
              ReflectionTestUtils.setField(job, "id", 70L);
              return job;
            });

    var response = service.previewCsv(1L, "SEAT_ADMIN", request);

    verify(csvJobRepository).save(captor.capture());
    assertEquals("FAILED", response.status());
    assertEquals(2, response.totalRows());
    assertEquals(1, response.invalidRows());
    assertEquals(2, response.previewRows().size());
    assertEquals("빈 컬럼이 있습니다.", response.previewRows().get(1).error());
    assertEquals(1, captor.getValue().getValidRows());
  }

  @Test
  void previewCsv_shouldRejectMissingRequiredHeaders() {
    var request =
        new AdminCsvPreviewRequestDto(
            "SEATS",
            "seats.csv",
            """
            section,rowLabel,seatNumber
            1루,A,1
            """);

    assertThrows(BusinessException.class, () -> service.previewCsv(1L, "SEAT_ADMIN", request));
  }

  @Test
  void applyCsv_shouldApplyValidSeatRowsAndWriteApplyReport() {
    Game game =
        Game.create("두산", "LG", OffsetDateTime.parse("2026-07-10T18:30:00+09:00"), "잠실 야구장");
    ReflectionTestUtils.setField(game, "id", 10L);
    var request =
        new AdminCsvPreviewRequestDto(
            "SEATS",
            "seats.csv",
            """
            gameId,section,rowLabel,seatNumber,grade,price
            10,1루,A,1,R,120000
            """);
    ArgumentCaptor<BookingOpsCsvJob> captor = ArgumentCaptor.forClass(BookingOpsCsvJob.class);
    when(csvJobRepository.save(any(BookingOpsCsvJob.class)))
        .thenAnswer(
            invocation -> {
              BookingOpsCsvJob job = invocation.getArgument(0);
              ReflectionTestUtils.setField(job, "id", 71L);
              return job;
            });

    service.previewCsv(1L, "SEAT_ADMIN", request);
    verify(csvJobRepository).save(captor.capture());
    BookingOpsCsvJob job = captor.getValue();
    when(csvJobRepository.findById(71L)).thenReturn(Optional.of(job));
    when(gameRepository.findById(10L)).thenReturn(Optional.of(game));
    when(seatRepository.findByGameIdAndSectionAndRowLabelAndSeatNumber(10L, "1루", "A", 1))
        .thenReturn(Optional.empty());
    when(seatRepository.save(any(Seat.class)))
        .thenAnswer(
            invocation -> {
              Seat seat = invocation.getArgument(0);
              ReflectionTestUtils.setField(seat, "id", 101L);
              return seat;
            });

    var response = service.applyCsv(1L, "SEAT_ADMIN", 71L);
    String report = service.downloadCsvJobReport(71L);

    assertEquals("APPLIED", response.status());
    assertEquals(1, response.appliedRows());
    assertEquals(
        """
        "gameId","section","rowLabel","seatNumber","grade","price","valid","error","applyResult"
        "10","1루","A","1","R","120000","true","","APPLIED"
        """,
        report);
    verify(seatRepository).save(any(Seat.class));
    verify(reportingProjectionSyncService).syncSeatsAfterCommit(anyList());
  }
}

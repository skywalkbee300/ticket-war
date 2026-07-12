package com.ticketwar.backend.bookingops.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ticketwar.backend.admin.audit.service.AdminAuditLogService;
import com.ticketwar.backend.booking.entity.BookingAudienceType;
import com.ticketwar.backend.booking.entity.BookingChannel;
import com.ticketwar.backend.bookingops.dto.AdminApprovalDecisionRequestDto;
import com.ticketwar.backend.bookingops.dto.AdminApprovalListResponseDto;
import com.ticketwar.backend.bookingops.dto.AdminApprovalRequestDto;
import com.ticketwar.backend.bookingops.dto.AdminApprovalResponseDto;
import com.ticketwar.backend.bookingops.dto.AdminBookingCalendarItemResponseDto;
import com.ticketwar.backend.bookingops.dto.AdminBookingCalendarResponseDto;
import com.ticketwar.backend.bookingops.dto.AdminBookingCalendarUpdateRequestDto;
import com.ticketwar.backend.bookingops.dto.AdminBookingOpsContentRequestDto;
import com.ticketwar.backend.bookingops.dto.AdminBookingOpsNoticeRequestDto;
import com.ticketwar.backend.bookingops.dto.AdminCsvJobListResponseDto;
import com.ticketwar.backend.bookingops.dto.AdminCsvJobResponseDto;
import com.ticketwar.backend.bookingops.dto.AdminCsvPreviewRequestDto;
import com.ticketwar.backend.bookingops.dto.AdminCsvRowPreviewDto;
import com.ticketwar.backend.bookingops.dto.BookingOpsContentListResponseDto;
import com.ticketwar.backend.bookingops.dto.BookingOpsContentResponseDto;
import com.ticketwar.backend.bookingops.dto.BookingOpsNoticeListResponseDto;
import com.ticketwar.backend.bookingops.dto.BookingOpsNoticeResponseDto;
import com.ticketwar.backend.bookingops.entity.BookingOpsApprovalRequest;
import com.ticketwar.backend.bookingops.entity.BookingOpsApprovalRequestType;
import com.ticketwar.backend.bookingops.entity.BookingOpsApprovalStatus;
import com.ticketwar.backend.bookingops.entity.BookingOpsContent;
import com.ticketwar.backend.bookingops.entity.BookingOpsContentType;
import com.ticketwar.backend.bookingops.entity.BookingOpsCsvJob;
import com.ticketwar.backend.bookingops.entity.BookingOpsCsvJobStatus;
import com.ticketwar.backend.bookingops.entity.BookingOpsCsvJobType;
import com.ticketwar.backend.bookingops.entity.BookingOpsNotice;
import com.ticketwar.backend.bookingops.entity.BookingOpsNoticeTargetScreen;
import com.ticketwar.backend.bookingops.repository.BookingOpsApprovalRequestRepository;
import com.ticketwar.backend.bookingops.repository.BookingOpsContentRepository;
import com.ticketwar.backend.bookingops.repository.BookingOpsCsvJobRepository;
import com.ticketwar.backend.bookingops.repository.BookingOpsNoticeRepository;
import com.ticketwar.backend.game.entity.Game;
import com.ticketwar.backend.game.entity.GameStatus;
import com.ticketwar.backend.game.entity.Seat;
import com.ticketwar.backend.game.entity.SeatGrade;
import com.ticketwar.backend.game.entity.SeatStatus;
import com.ticketwar.backend.game.exception.GameErrorCode;
import com.ticketwar.backend.game.repository.GameRepository;
import com.ticketwar.backend.game.repository.SeatRepository;
import com.ticketwar.backend.global.cache.OpsCacheNames;
import com.ticketwar.backend.global.exception.BusinessException;
import com.ticketwar.backend.global.exception.CommonErrorCode;
import com.ticketwar.backend.integration.reportingservice.ReportingProjectionSyncService;
import com.ticketwar.backend.pricing.entity.BookingAccessGrant;
import com.ticketwar.backend.pricing.entity.DiscountType;
import com.ticketwar.backend.pricing.entity.PricingPolicy;
import com.ticketwar.backend.pricing.entity.TicketType;
import com.ticketwar.backend.pricing.repository.BookingAccessGrantRepository;
import com.ticketwar.backend.pricing.repository.PricingPolicyRepository;
import com.ticketwar.backend.reservation.service.ReservationPolicyService;
import com.ticketwar.backend.reservation.service.ReservationPolicySnapshot;
import com.ticketwar.backend.user.repository.UserRepository;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Caching;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class BookingOpsGovernanceService {

  private static final long PRESALE_OPEN_LEAD_DAYS = 1;
  private static final long EARLY_PRESALE_OPEN_LEAD_DAYS = 2;
  private static final int MAX_CSV_PREVIEW_ROWS = 50;
  private static final TypeReference<CsvPreviewPayload> CSV_PREVIEW_TYPE = new TypeReference<>() {};

  private final GameRepository gameRepository;
  private final SeatRepository seatRepository;
  private final ReservationPolicyService reservationPolicyService;
  private final BookingOpsNoticeRepository noticeRepository;
  private final BookingOpsContentRepository contentRepository;
  private final BookingOpsApprovalRequestRepository approvalRequestRepository;
  private final BookingOpsCsvJobRepository csvJobRepository;
  private final PricingPolicyRepository pricingPolicyRepository;
  private final BookingAccessGrantRepository bookingAccessGrantRepository;
  private final UserRepository userRepository;
  private final AdminAuditLogService adminAuditLogService;
  private final ReportingProjectionSyncService reportingProjectionSyncService;
  private final ObjectMapper objectMapper = new ObjectMapper();
  private final Clock clock;

  public BookingOpsGovernanceService(
      GameRepository gameRepository,
      SeatRepository seatRepository,
      ReservationPolicyService reservationPolicyService,
      BookingOpsNoticeRepository noticeRepository,
      BookingOpsContentRepository contentRepository,
      BookingOpsApprovalRequestRepository approvalRequestRepository,
      BookingOpsCsvJobRepository csvJobRepository,
      PricingPolicyRepository pricingPolicyRepository,
      BookingAccessGrantRepository bookingAccessGrantRepository,
      UserRepository userRepository,
      AdminAuditLogService adminAuditLogService,
      ReportingProjectionSyncService reportingProjectionSyncService,
      Clock clock) {
    this.gameRepository = gameRepository;
    this.seatRepository = seatRepository;
    this.reservationPolicyService = reservationPolicyService;
    this.noticeRepository = noticeRepository;
    this.contentRepository = contentRepository;
    this.approvalRequestRepository = approvalRequestRepository;
    this.csvJobRepository = csvJobRepository;
    this.pricingPolicyRepository = pricingPolicyRepository;
    this.bookingAccessGrantRepository = bookingAccessGrantRepository;
    this.userRepository = userRepository;
    this.adminAuditLogService = adminAuditLogService;
    this.reportingProjectionSyncService = reportingProjectionSyncService;
    this.clock = clock;
  }

  @Transactional(readOnly = true)
  public AdminBookingCalendarResponseDto getBookingCalendar() {
    List<AdminBookingCalendarItemResponseDto> games =
        gameRepository.findAllByOrderByStartsAtAsc().stream().map(this::toCalendarItem).toList();
    return new AdminBookingCalendarResponseDto(games);
  }

  @Transactional
  public AdminBookingCalendarItemResponseDto updateBookingSchedule(
      Long adminId, String actorRole, Long gameId, AdminBookingCalendarUpdateRequestDto request) {
    Game game = getGame(gameId);
    game.updateBasicInfo(
        game.getHomeTeam(), game.getAwayTeam(), request.startsAt(), game.getStadiumName());
    game.markScheduled(normalizeOptional(request.reason()));
    reportingProjectionSyncService.syncGameAfterCommit(game);
    adminAuditLogService.record(
        adminId,
        actorRole,
        "BOOKING_OPEN_SCHEDULE_UPDATED",
        "GAME",
        String.valueOf(gameId),
        normalizeOptional(request.reason()),
        null,
        "GAME",
        String.valueOf(gameId));
    return toCalendarItem(game);
  }

  @Transactional(readOnly = true)
  public BookingOpsNoticeListResponseDto getAdminNotices() {
    return new BookingOpsNoticeListResponseDto(
        noticeRepository.findAllByOrderByPriorityDescIdDesc().stream()
            .map(this::toNoticeResponse)
            .toList());
  }

  @Transactional(readOnly = true)
  public BookingOpsNoticeListResponseDto getActiveNotices(String targetScreen) {
    BookingOpsNoticeTargetScreen screen = parseTargetScreen(targetScreen);
    OffsetDateTime now = now();
    return new BookingOpsNoticeListResponseDto(
        noticeRepository
            .findAllByActiveTrueAndTargetScreenInAndStartsAtLessThanEqualAndEndsAtGreaterThanEqualOrderByPriorityDescIdDesc(
                List.of(BookingOpsNoticeTargetScreen.GLOBAL, screen), now, now)
            .stream()
            .map(this::toNoticeResponse)
            .toList());
  }

  @Transactional
  public BookingOpsNoticeResponseDto createNotice(
      Long adminId, String actorRole, AdminBookingOpsNoticeRequestDto request) {
    validateNotice(request);
    BookingOpsNotice notice =
        BookingOpsNotice.create(
            normalizeRequired(request.title(), "공지 제목은 필수입니다."),
            normalizeRequired(request.message(), "공지 내용은 필수입니다."),
            parseTargetScreen(request.targetScreen()),
            request.priority(),
            request.startsAt(),
            request.endsAt(),
            request.active(),
            adminId,
            now());
    BookingOpsNotice saved = noticeRepository.save(notice);
    adminAuditLogService.record(
        adminId,
        actorRole,
        "BOOKING_OPS_NOTICE_CREATED",
        "NOTICE",
        String.valueOf(saved.getId()),
        saved.getTitle(),
        null,
        "SCREEN",
        saved.getTargetScreen().name());
    return toNoticeResponse(saved);
  }

  @Transactional
  public BookingOpsNoticeResponseDto updateNotice(
      Long adminId, String actorRole, Long noticeId, AdminBookingOpsNoticeRequestDto request) {
    validateNotice(request);
    BookingOpsNotice notice =
        noticeRepository
            .findById(noticeId)
            .orElseThrow(() -> new BusinessException(CommonErrorCode.NOT_FOUND));
    notice.update(
        normalizeRequired(request.title(), "공지 제목은 필수입니다."),
        normalizeRequired(request.message(), "공지 내용은 필수입니다."),
        parseTargetScreen(request.targetScreen()),
        request.priority(),
        request.startsAt(),
        request.endsAt(),
        request.active(),
        adminId,
        now());
    adminAuditLogService.record(
        adminId,
        actorRole,
        "BOOKING_OPS_NOTICE_UPDATED",
        "NOTICE",
        String.valueOf(notice.getId()),
        notice.getTitle(),
        null,
        "SCREEN",
        notice.getTargetScreen().name());
    return toNoticeResponse(notice);
  }

  @Transactional(readOnly = true)
  public BookingOpsContentListResponseDto getAdminContents() {
    return new BookingOpsContentListResponseDto(
        contentRepository.findAllByOrderByPriorityDescIdDesc().stream()
            .map(this::toContentResponse)
            .toList());
  }

  @Transactional(readOnly = true)
  public BookingOpsContentListResponseDto getActiveContents(String targetScreen) {
    BookingOpsNoticeTargetScreen screen = parseTargetScreen(targetScreen);
    return new BookingOpsContentListResponseDto(
        contentRepository
            .findAllByActiveTrueAndTargetScreenInOrderByPriorityDescIdDesc(
                List.of(BookingOpsNoticeTargetScreen.GLOBAL, screen))
            .stream()
            .map(this::toContentResponse)
            .toList());
  }

  @Transactional
  public BookingOpsContentResponseDto createContent(
      Long adminId, String actorRole, AdminBookingOpsContentRequestDto request) {
    BookingOpsContent content =
        BookingOpsContent.create(
            parseContentType(request.contentType()),
            normalizeRequired(request.contentKey(), "콘텐츠 key는 필수입니다."),
            normalizeRequired(request.title(), "콘텐츠 제목은 필수입니다."),
            normalizeRequired(request.body(), "콘텐츠 내용은 필수입니다."),
            normalizeOptional(request.imageUrl()),
            parseTargetScreen(request.targetScreen()),
            request.priority(),
            request.active(),
            adminId,
            now());
    BookingOpsContent saved = contentRepository.save(content);
    adminAuditLogService.record(
        adminId,
        actorRole,
        "BOOKING_OPS_CONTENT_CREATED",
        "CONTENT",
        String.valueOf(saved.getId()),
        saved.getTitle(),
        null,
        saved.getContentType().name(),
        saved.getContentKey());
    return toContentResponse(saved);
  }

  @Transactional
  public BookingOpsContentResponseDto updateContent(
      Long adminId, String actorRole, Long contentId, AdminBookingOpsContentRequestDto request) {
    BookingOpsContent content =
        contentRepository
            .findById(contentId)
            .orElseThrow(() -> new BusinessException(CommonErrorCode.NOT_FOUND));
    content.update(
        parseContentType(request.contentType()),
        normalizeRequired(request.contentKey(), "콘텐츠 key는 필수입니다."),
        normalizeRequired(request.title(), "콘텐츠 제목은 필수입니다."),
        normalizeRequired(request.body(), "콘텐츠 내용은 필수입니다."),
        normalizeOptional(request.imageUrl()),
        parseTargetScreen(request.targetScreen()),
        request.priority(),
        request.active(),
        adminId,
        now());
    adminAuditLogService.record(
        adminId,
        actorRole,
        "BOOKING_OPS_CONTENT_UPDATED",
        "CONTENT",
        String.valueOf(content.getId()),
        content.getTitle(),
        null,
        content.getContentType().name(),
        content.getContentKey());
    return toContentResponse(content);
  }

  @Transactional(readOnly = true)
  public AdminApprovalListResponseDto getApprovals(String status) {
    List<BookingOpsApprovalRequest> approvals =
        normalizeOptional(status) == null
            ? approvalRequestRepository.findAllByOrderByCreatedAtDescIdDesc()
            : approvalRequestRepository.findAllByStatusOrderByCreatedAtDescIdDesc(
                parseApprovalStatus(status));
    return new AdminApprovalListResponseDto(
        approvals.stream().map(this::toApprovalResponse).toList());
  }

  @Transactional
  public AdminApprovalResponseDto createApprovalRequest(
      Long adminId, String actorRole, AdminApprovalRequestDto request) {
    BookingOpsApprovalRequest approval =
        BookingOpsApprovalRequest.create(
            parseApprovalRequestType(request.requestType()),
            normalizeRequired(request.targetId(), "승인 대상은 필수입니다."),
            normalizeRequired(request.summary(), "승인 요약은 필수입니다."),
            normalizeRequired(request.payload(), "승인 payload는 필수입니다."),
            normalizeOptional(request.reason()),
            adminId,
            now());
    BookingOpsApprovalRequest saved = approvalRequestRepository.save(approval);
    adminAuditLogService.record(
        adminId,
        actorRole,
        "BOOKING_OPS_APPROVAL_REQUESTED",
        "APPROVAL",
        String.valueOf(saved.getId()),
        saved.getSummary(),
        null,
        saved.getRequestType().name(),
        saved.getTargetId());
    return toApprovalResponse(saved);
  }

  @Transactional
  public AdminApprovalResponseDto approve(
      Long adminId, String actorRole, Long approvalId, AdminApprovalDecisionRequestDto request) {
    BookingOpsApprovalRequest approval = getApproval(approvalId);
    approval.approve(adminId, normalizeOptional(request.reason()), now());
    adminAuditLogService.record(
        adminId,
        actorRole,
        "BOOKING_OPS_APPROVAL_APPROVED",
        "APPROVAL",
        String.valueOf(approval.getId()),
        approval.getReason(),
        null,
        approval.getRequestType().name(),
        approval.getTargetId());
    return toApprovalResponse(approval);
  }

  @Transactional
  public AdminApprovalResponseDto reject(
      Long adminId, String actorRole, Long approvalId, AdminApprovalDecisionRequestDto request) {
    BookingOpsApprovalRequest approval = getApproval(approvalId);
    approval.reject(adminId, normalizeOptional(request.reason()), now());
    adminAuditLogService.record(
        adminId,
        actorRole,
        "BOOKING_OPS_APPROVAL_REJECTED",
        "APPROVAL",
        String.valueOf(approval.getId()),
        approval.getReason(),
        null,
        approval.getRequestType().name(),
        approval.getTargetId());
    return toApprovalResponse(approval);
  }

  @Transactional
  public AdminApprovalResponseDto apply(Long adminId, String actorRole, Long approvalId) {
    BookingOpsApprovalRequest approval = getApproval(approvalId);
    approval.markApplied(adminId, now());
    adminAuditLogService.record(
        adminId,
        actorRole,
        "BOOKING_OPS_APPROVAL_APPLIED",
        "APPROVAL",
        String.valueOf(approval.getId()),
        approval.getSummary(),
        null,
        approval.getRequestType().name(),
        approval.getTargetId());
    return toApprovalResponse(approval);
  }

  @Transactional
  public AdminCsvJobResponseDto previewCsv(
      Long adminId, String actorRole, AdminCsvPreviewRequestDto request) {
    BookingOpsCsvJobType jobType = parseCsvJobType(request.jobType());
    CsvPreviewPayload payload = parseCsv(jobType, request.content());
    BookingOpsCsvJobStatus status =
        payload.invalidRows() == 0
            ? BookingOpsCsvJobStatus.VALIDATED
            : BookingOpsCsvJobStatus.FAILED;
    BookingOpsCsvJob job =
        BookingOpsCsvJob.create(
            jobType,
            normalizeRequired(request.fileName(), "파일명은 필수입니다."),
            status,
            payload.totalRows(),
            payload.validRows(),
            payload.invalidRows(),
            writePreviewPayload(payload),
            buildFailureReport(payload.previewRows()),
            adminId,
            now());
    BookingOpsCsvJob saved = csvJobRepository.save(job);
    adminAuditLogService.record(
        adminId,
        actorRole,
        "BOOKING_OPS_CSV_PREVIEWED",
        "CSV_JOB",
        String.valueOf(saved.getId()),
        saved.getFileName(),
        null,
        saved.getJobType().name(),
        String.valueOf(saved.getId()));
    return toCsvJobResponse(saved);
  }

  @Transactional
  @Caching(
      evict = {
        @CacheEvict(cacheNames = OpsCacheNames.GAME_LIST, allEntries = true),
        @CacheEvict(cacheNames = OpsCacheNames.ACTIVE_PRICING_POLICIES, allEntries = true)
      })
  public AdminCsvJobResponseDto applyCsv(Long adminId, String actorRole, Long jobId) {
    BookingOpsCsvJob job =
        csvJobRepository
            .findById(jobId)
            .orElseThrow(() -> new BusinessException(CommonErrorCode.NOT_FOUND));
    if (job.getStatus() == BookingOpsCsvJobStatus.APPLIED
        || job.getStatus() == BookingOpsCsvJobStatus.PARTIALLY_APPLIED) {
      return toCsvJobResponse(job);
    }

    CsvPreviewPayload payload = readPreviewPayload(job.getPreviewJson());
    int appliedRows = 0;
    int failedRows = 0;
    List<Game> projectionGames = new ArrayList<>();
    List<Seat> projectionSeats = new ArrayList<>();
    StringBuilder applyReport = new StringBuilder();
    for (AdminCsvRowPreviewDto row : payload.applyRows()) {
      if (!row.valid()) {
        failedRows++;
        appendApplyReport(applyReport, row.rowNumber(), row.error());
        continue;
      }
      try {
        CsvProjectionChange projectionChange =
            applyCsvRow(job.getJobType(), payload.headers(), row.values());
        if (projectionChange.game() != null) {
          projectionGames.add(projectionChange.game());
        }
        if (projectionChange.seat() != null) {
          projectionSeats.add(projectionChange.seat());
        }
        appliedRows++;
        appendApplyReport(applyReport, row.rowNumber(), "APPLIED");
      } catch (RuntimeException exception) {
        failedRows++;
        appendApplyReport(applyReport, row.rowNumber(), exception.getMessage());
      }
    }

    BookingOpsCsvJobStatus status =
        failedRows == 0 ? BookingOpsCsvJobStatus.APPLIED : BookingOpsCsvJobStatus.PARTIALLY_APPLIED;
    if (appliedRows == 0 && failedRows > 0) {
      status = BookingOpsCsvJobStatus.FAILED;
    }
    job.markApplied(status, appliedRows, applyReport.toString(), adminId, now());
    projectionGames.forEach(reportingProjectionSyncService::syncGameAfterCommit);
    reportingProjectionSyncService.syncSeatsAfterCommit(projectionSeats);
    adminAuditLogService.record(
        adminId,
        actorRole,
        "BOOKING_OPS_CSV_APPLIED",
        "CSV_JOB",
        String.valueOf(job.getId()),
        "appliedRows=" + appliedRows + ", failedRows=" + failedRows,
        null,
        job.getJobType().name(),
        String.valueOf(job.getId()));
    return toCsvJobResponse(job);
  }

  @Transactional(readOnly = true)
  public AdminCsvJobListResponseDto getCsvJobs() {
    return new AdminCsvJobListResponseDto(
        csvJobRepository.findAllByOrderByCreatedAtDescIdDesc().stream()
            .map(this::toCsvJobResponse)
            .toList());
  }

  @Transactional(readOnly = true)
  public String downloadCsvJobReport(Long jobId) {
    BookingOpsCsvJob job =
        csvJobRepository
            .findById(jobId)
            .orElseThrow(() -> new BusinessException(CommonErrorCode.NOT_FOUND));
    CsvPreviewPayload payload = readPreviewPayload(job.getPreviewJson());
    Map<Integer, String> applyResults = parseRowReport(job.getApplyReport());
    StringBuilder builder = new StringBuilder();
    appendCsvRow(builder, concat(payload.headers(), List.of("valid", "error", "applyResult")));
    for (AdminCsvRowPreviewDto row : payload.previewRows()) {
      appendCsvRow(
          builder,
          concat(
              row.values(),
              List.of(
                  String.valueOf(row.valid()),
                  row.error() == null ? "" : row.error(),
                  applyResults.getOrDefault(row.rowNumber(), ""))));
    }
    return builder.toString();
  }

  private AdminBookingCalendarItemResponseDto toCalendarItem(Game game) {
    ReservationPolicySnapshot policy = reservationPolicyService.resolveForGame(game);
    OffsetDateTime generalOpenAt = game.getStartsAt().minusMinutes(policy.openMinutesBeforeGame());
    OffsetDateTime closeAt = game.getStartsAt().minusMinutes(policy.closeMinutesBeforeGame());
    return new AdminBookingCalendarItemResponseDto(
        game.getId(),
        game.getHomeTeam(),
        game.getAwayTeam(),
        game.getStadiumName(),
        game.getStartsAt(),
        game.getStatus().name(),
        game.getStatusReason(),
        generalOpenAt.minusDays(EARLY_PRESALE_OPEN_LEAD_DAYS),
        generalOpenAt.minusDays(PRESALE_OPEN_LEAD_DAYS),
        generalOpenAt,
        closeAt,
        resolveOpenStatus(game, generalOpenAt, closeAt));
  }

  private String resolveOpenStatus(
      Game game, OffsetDateTime generalOpenAt, OffsetDateTime closeAt) {
    if (game.getStatus() == GameStatus.CANCELED) {
      return "CANCELED";
    }
    if (game.getStatus() == GameStatus.POSTPONED) {
      return "POSTPONED";
    }
    OffsetDateTime now = now();
    if (now.isBefore(generalOpenAt)) {
      return "SCHEDULED";
    }
    if (now.isAfter(closeAt)) {
      return "CLOSED";
    }
    return "OPEN";
  }

  private void validateNotice(AdminBookingOpsNoticeRequestDto request) {
    if (!request.startsAt().isBefore(request.endsAt())) {
      throw new BusinessException(CommonErrorCode.INVALID_REQUEST, "공지 종료 시각은 시작 시각 이후여야 합니다.");
    }
  }

  private CsvPreviewPayload parseCsv(BookingOpsCsvJobType jobType, String content) {
    List<String> lines =
        Arrays.stream(content.split("\\R"))
            .map(String::trim)
            .filter(line -> !line.isBlank())
            .toList();
    if (lines.isEmpty()) {
      throw new BusinessException(CommonErrorCode.INVALID_REQUEST, "CSV 내용이 비어 있습니다.");
    }

    List<String> headers = splitCsvLine(lines.get(0));
    if (headers.isEmpty() || headers.stream().anyMatch(String::isBlank)) {
      throw new BusinessException(CommonErrorCode.INVALID_REQUEST, "CSV 헤더를 확인해 주세요.");
    }
    validateRequiredCsvHeaders(jobType, headers);

    List<AdminCsvRowPreviewDto> rows = new ArrayList<>();
    List<AdminCsvRowPreviewDto> previewRows = new ArrayList<>();
    int validRows = 0;
    int invalidRows = 0;
    for (int i = 1; i < lines.size(); i++) {
      List<String> values = splitCsvLine(lines.get(i));
      String error = validateCsvRow(headers, values);
      boolean valid = error == null;
      if (valid) {
        validRows++;
      } else {
        invalidRows++;
      }
      AdminCsvRowPreviewDto row = new AdminCsvRowPreviewDto(i + 1, values, valid, error);
      rows.add(row);
      if (previewRows.size() < MAX_CSV_PREVIEW_ROWS) {
        previewRows.add(row);
      }
    }
    return new CsvPreviewPayload(
        headers, rows, previewRows, lines.size() - 1, validRows, invalidRows);
  }

  private List<String> splitCsvLine(String line) {
    return Arrays.stream(line.split(",", -1)).map(String::trim).toList();
  }

  private String validateCsvRow(List<String> headers, List<String> values) {
    if (values.size() != headers.size()) {
      return "헤더 수와 컬럼 수가 일치하지 않습니다.";
    }
    if (values.stream().anyMatch(String::isBlank)) {
      return "빈 컬럼이 있습니다.";
    }
    return null;
  }

  private void validateRequiredCsvHeaders(BookingOpsCsvJobType jobType, List<String> headers) {
    List<String> normalizedHeaders = headers.stream().map(this::normalizeHeader).toList();
    List<String> requiredHeaders =
        switch (jobType) {
          case GAMES -> List.of("hometeam", "awayteam", "startsat", "stadiumname");
          case SEATS -> List.of("gameid", "section", "rowlabel", "seatnumber", "grade", "price");
          case PRICING -> List.of("name");
          case MEMBERSHIP_TARGETS -> List.of("userid", "audiencetype", "startsat", "endsat");
        };
    List<String> missingHeaders =
        requiredHeaders.stream().filter(header -> !normalizedHeaders.contains(header)).toList();
    if (!missingHeaders.isEmpty()) {
      throw new BusinessException(
          CommonErrorCode.INVALID_REQUEST,
          "CSV 필수 헤더가 누락되었습니다: " + String.join(", ", missingHeaders));
    }
  }

  private String buildFailureReport(List<AdminCsvRowPreviewDto> rows) {
    StringBuilder builder = new StringBuilder();
    rows.stream()
        .filter(row -> !row.valid())
        .forEach(
            row ->
                builder
                    .append("row ")
                    .append(row.rowNumber())
                    .append(": ")
                    .append(row.error())
                    .append("\n"));
    String result = builder.toString();
    return result.isBlank() ? null : result;
  }

  private String writePreviewPayload(CsvPreviewPayload payload) {
    try {
      return objectMapper.writeValueAsString(payload);
    } catch (JsonProcessingException exception) {
      throw new BusinessException(CommonErrorCode.INTERNAL_SERVER_ERROR);
    }
  }

  private CsvPreviewPayload readPreviewPayload(String value) {
    try {
      return objectMapper.readValue(value, CSV_PREVIEW_TYPE);
    } catch (JsonProcessingException exception) {
      throw new BusinessException(CommonErrorCode.INTERNAL_SERVER_ERROR);
    }
  }

  private BookingOpsNoticeResponseDto toNoticeResponse(BookingOpsNotice notice) {
    return new BookingOpsNoticeResponseDto(
        notice.getId(),
        notice.getTitle(),
        notice.getMessage(),
        notice.getTargetScreen().name(),
        notice.getPriority(),
        notice.getStartsAt(),
        notice.getEndsAt(),
        notice.isActive(),
        notice.getCreatedAt(),
        notice.getUpdatedAt());
  }

  private BookingOpsContentResponseDto toContentResponse(BookingOpsContent content) {
    return new BookingOpsContentResponseDto(
        content.getId(),
        content.getContentType().name(),
        content.getContentKey(),
        content.getTitle(),
        content.getBody(),
        content.getImageUrl(),
        content.getTargetScreen().name(),
        content.getPriority(),
        content.isActive(),
        content.getCreatedAt(),
        content.getUpdatedAt());
  }

  private AdminApprovalResponseDto toApprovalResponse(BookingOpsApprovalRequest approval) {
    return new AdminApprovalResponseDto(
        approval.getId(),
        approval.getRequestType().name(),
        approval.getTargetId(),
        approval.getSummary(),
        approval.getPayload(),
        approval.getStatus().name(),
        approval.getRequestedBy(),
        approval.getReviewedBy(),
        approval.getReason(),
        approval.getCreatedAt(),
        approval.getReviewedAt(),
        approval.getAppliedAt());
  }

  private AdminCsvJobResponseDto toCsvJobResponse(BookingOpsCsvJob job) {
    CsvPreviewPayload payload = readPreviewPayload(job.getPreviewJson());
    return new AdminCsvJobResponseDto(
        job.getId(),
        job.getJobType().name(),
        job.getFileName(),
        job.getStatus().name(),
        job.getTotalRows(),
        job.getValidRows(),
        job.getInvalidRows(),
        payload.headers(),
        payload.previewRows(),
        job.getFailureReport(),
        job.getAppliedRows(),
        job.getApplyReport(),
        job.getAppliedAt(),
        job.getCreatedAt());
  }

  private CsvProjectionChange applyCsvRow(
      BookingOpsCsvJobType jobType, List<String> headers, List<String> values) {
    Map<String, String> row = toRowMap(headers, values);
    return switch (jobType) {
      case GAMES -> new CsvProjectionChange(applyGameRow(row), null);
      case SEATS -> new CsvProjectionChange(null, applySeatRow(row));
      case PRICING -> {
        applyPricingRow(row);
        yield CsvProjectionChange.NONE;
      }
      case MEMBERSHIP_TARGETS -> {
        applyMembershipTargetRow(row);
        yield CsvProjectionChange.NONE;
      }
    };
  }

  private Game applyGameRow(Map<String, String> row) {
    Game game =
        Game.create(
            required(row, "hometeam"),
            required(row, "awayteam"),
            parseOffsetDateTime(required(row, "startsat")),
            required(row, "stadiumname"));
    return gameRepository.save(game);
  }

  private Seat applySeatRow(Map<String, String> row) {
    Long gameId = parseLong(required(row, "gameid"));
    Game game = getGame(gameId);
    String section = required(row, "section");
    String rowLabel = required(row, "rowlabel");
    Integer seatNumber = parseInteger(required(row, "seatnumber"));
    SeatGrade grade = parseEnum(SeatGrade.class, required(row, "grade"));
    Integer price = parseInteger(required(row, "price"));
    Seat seat =
        seatRepository
            .findByGameIdAndSectionAndRowLabelAndSeatNumber(gameId, section, rowLabel, seatNumber)
            .orElse(null);
    if (seat == null) {
      return seatRepository.save(
          Seat.create(game, section, rowLabel, seatNumber, grade, price, SeatStatus.AVAILABLE));
    }
    seat.updateInventoryInfo(section, rowLabel, seatNumber, grade, price);
    return seat;
  }

  private void applyPricingRow(Map<String, String> row) {
    PricingPolicy policy =
        PricingPolicy.create(
            required(row, "name"),
            parseNullableLong(row.get("gameid")),
            normalizeOptional(row.get("section")),
            parseNullableEnum(SeatGrade.class, row.get("grade")),
            parseNullableEnum(BookingChannel.class, row.get("bookingchannel")),
            parseNullableEnum(TicketType.class, row.get("tickettype")),
            parseNullableInteger(row.get("basepriceoverride")),
            parseNullableEnum(DiscountType.class, row.get("discounttype")),
            parseNullableInteger(row.get("discountvalue")),
            parseNullableBoolean(row.get("active"), true),
            parseNullableInteger(row.get("priority")));
    pricingPolicyRepository.save(policy);
  }

  private void applyMembershipTargetRow(Map<String, String> row) {
    Long userId = parseLong(required(row, "userid"));
    if (!userRepository.existsById(userId)) {
      throw new BusinessException(CommonErrorCode.NOT_FOUND, "사용자를 찾을 수 없습니다.");
    }
    Long gameId = parseNullableLong(row.get("gameid"));
    if (gameId != null && !gameRepository.existsById(gameId)) {
      throw new BusinessException(GameErrorCode.GAME_NOT_FOUND);
    }
    BookingAccessGrant grant =
        BookingAccessGrant.create(
            userId,
            gameId,
            parseEnum(BookingAudienceType.class, required(row, "audiencetype")),
            parseOffsetDateTime(required(row, "startsat")),
            parseOffsetDateTime(required(row, "endsat")),
            parseNullableBoolean(row.get("active"), true));
    bookingAccessGrantRepository.save(grant);
  }

  private Map<String, String> toRowMap(List<String> headers, List<String> values) {
    Map<String, String> row = new LinkedHashMap<>();
    for (int index = 0; index < headers.size(); index++) {
      row.put(normalizeHeader(headers.get(index)), values.get(index));
    }
    return row;
  }

  private record CsvProjectionChange(Game game, Seat seat) {
    private static final CsvProjectionChange NONE = new CsvProjectionChange(null, null);
  }

  private String normalizeHeader(String header) {
    return header == null
        ? ""
        : header.replace("_", "").replace("-", "").trim().toLowerCase(Locale.ROOT);
  }

  private String required(Map<String, String> row, String key) {
    String value = normalizeOptional(row.get(key));
    if (value == null) {
      throw new BusinessException(CommonErrorCode.INVALID_REQUEST, "필수 컬럼이 누락되었습니다: " + key);
    }
    return value;
  }

  private void appendApplyReport(StringBuilder builder, int rowNumber, String message) {
    builder.append("row ").append(rowNumber).append(": ");
    builder.append(message == null || message.isBlank() ? "FAILED" : message.replace(",", " "));
    builder.append("\n");
  }

  private List<String> concat(List<String> left, List<String> right) {
    List<String> result = new ArrayList<>(left);
    result.addAll(right);
    return result;
  }

  private void appendCsvRow(StringBuilder builder, List<String> values) {
    for (int index = 0; index < values.size(); index++) {
      if (index > 0) {
        builder.append(',');
      }
      builder.append(csvEscape(values.get(index)));
    }
    builder.append('\n');
  }

  private String csvEscape(String value) {
    if (value == null) {
      return "";
    }
    return "\"" + value.replace("\"", "\"\"") + "\"";
  }

  private Map<Integer, String> parseRowReport(String report) {
    Map<Integer, String> results = new LinkedHashMap<>();
    if (report == null || report.isBlank()) {
      return results;
    }
    for (String line : report.split("\\R")) {
      String trimmed = line.trim();
      if (!trimmed.startsWith("row ")) {
        continue;
      }
      int separatorIndex = trimmed.indexOf(':');
      if (separatorIndex < 5) {
        continue;
      }
      try {
        Integer rowNumber = Integer.parseInt(trimmed.substring(4, separatorIndex).trim());
        results.put(rowNumber, trimmed.substring(separatorIndex + 1).trim());
      } catch (NumberFormatException ignored) {
        // Ignore malformed report lines so one bad line does not break report download.
      }
    }
    return results;
  }

  private BookingOpsApprovalRequest getApproval(Long approvalId) {
    return approvalRequestRepository
        .findById(approvalId)
        .orElseThrow(() -> new BusinessException(CommonErrorCode.NOT_FOUND));
  }

  private Game getGame(Long gameId) {
    return gameRepository
        .findById(gameId)
        .orElseThrow(() -> new BusinessException(GameErrorCode.GAME_NOT_FOUND));
  }

  private BookingOpsNoticeTargetScreen parseTargetScreen(String value) {
    return parseEnum(BookingOpsNoticeTargetScreen.class, value);
  }

  private BookingOpsApprovalRequestType parseApprovalRequestType(String value) {
    return parseEnum(BookingOpsApprovalRequestType.class, value);
  }

  private BookingOpsApprovalStatus parseApprovalStatus(String value) {
    return parseEnum(BookingOpsApprovalStatus.class, value);
  }

  private BookingOpsCsvJobType parseCsvJobType(String value) {
    return parseEnum(BookingOpsCsvJobType.class, value);
  }

  private BookingOpsContentType parseContentType(String value) {
    return parseEnum(BookingOpsContentType.class, value);
  }

  private <T extends Enum<T>> T parseEnum(Class<T> enumType, String value) {
    try {
      return Enum.valueOf(enumType, normalizeRequired(value, "필수 값입니다.").toUpperCase(Locale.ROOT));
    } catch (IllegalArgumentException exception) {
      throw new BusinessException(CommonErrorCode.INVALID_REQUEST);
    }
  }

  private <T extends Enum<T>> T parseNullableEnum(Class<T> enumType, String value) {
    String normalized = normalizeOptional(value);
    return normalized == null ? null : parseEnum(enumType, normalized);
  }

  private Long parseLong(String value) {
    try {
      return Long.parseLong(value);
    } catch (NumberFormatException exception) {
      throw new BusinessException(CommonErrorCode.INVALID_REQUEST);
    }
  }

  private Long parseNullableLong(String value) {
    String normalized = normalizeOptional(value);
    return normalized == null ? null : parseLong(normalized);
  }

  private Integer parseInteger(String value) {
    try {
      return Integer.parseInt(value);
    } catch (NumberFormatException exception) {
      throw new BusinessException(CommonErrorCode.INVALID_REQUEST);
    }
  }

  private Integer parseNullableInteger(String value) {
    String normalized = normalizeOptional(value);
    return normalized == null ? null : parseInteger(normalized);
  }

  private Boolean parseNullableBoolean(String value, Boolean fallback) {
    String normalized = normalizeOptional(value);
    return normalized == null ? fallback : Boolean.parseBoolean(normalized);
  }

  private OffsetDateTime parseOffsetDateTime(String value) {
    try {
      return OffsetDateTime.parse(value);
    } catch (RuntimeException exception) {
      throw new BusinessException(CommonErrorCode.INVALID_REQUEST);
    }
  }

  private String normalizeRequired(String value, String message) {
    String normalized = normalizeOptional(value);
    if (normalized == null) {
      throw new BusinessException(CommonErrorCode.INVALID_REQUEST, message);
    }
    return normalized;
  }

  private String normalizeOptional(String value) {
    if (value == null || value.isBlank()) {
      return null;
    }
    return value.trim();
  }

  private OffsetDateTime now() {
    return OffsetDateTime.now(clock);
  }

  private record CsvPreviewPayload(
      List<String> headers,
      List<AdminCsvRowPreviewDto> rows,
      List<AdminCsvRowPreviewDto> previewRows,
      int totalRows,
      int validRows,
      int invalidRows) {
    private List<AdminCsvRowPreviewDto> applyRows() {
      return rows == null ? previewRows : rows;
    }
  }
}

package com.ticketwar.backend.bookingops.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ticketwar.backend.admin.audit.service.AdminAuditLogService;
import com.ticketwar.backend.bookingops.dto.AdminApprovalDecisionRequestDto;
import com.ticketwar.backend.bookingops.dto.AdminApprovalListResponseDto;
import com.ticketwar.backend.bookingops.dto.AdminApprovalRequestDto;
import com.ticketwar.backend.bookingops.dto.AdminApprovalResponseDto;
import com.ticketwar.backend.bookingops.dto.AdminBookingCalendarItemResponseDto;
import com.ticketwar.backend.bookingops.dto.AdminBookingCalendarResponseDto;
import com.ticketwar.backend.bookingops.dto.AdminBookingCalendarUpdateRequestDto;
import com.ticketwar.backend.bookingops.dto.AdminBookingOpsNoticeRequestDto;
import com.ticketwar.backend.bookingops.dto.AdminCsvJobListResponseDto;
import com.ticketwar.backend.bookingops.dto.AdminCsvJobResponseDto;
import com.ticketwar.backend.bookingops.dto.AdminCsvPreviewRequestDto;
import com.ticketwar.backend.bookingops.dto.AdminCsvRowPreviewDto;
import com.ticketwar.backend.bookingops.dto.BookingOpsNoticeListResponseDto;
import com.ticketwar.backend.bookingops.dto.BookingOpsNoticeResponseDto;
import com.ticketwar.backend.bookingops.entity.BookingOpsApprovalRequest;
import com.ticketwar.backend.bookingops.entity.BookingOpsApprovalRequestType;
import com.ticketwar.backend.bookingops.entity.BookingOpsApprovalStatus;
import com.ticketwar.backend.bookingops.entity.BookingOpsCsvJob;
import com.ticketwar.backend.bookingops.entity.BookingOpsCsvJobStatus;
import com.ticketwar.backend.bookingops.entity.BookingOpsCsvJobType;
import com.ticketwar.backend.bookingops.entity.BookingOpsNotice;
import com.ticketwar.backend.bookingops.entity.BookingOpsNoticeTargetScreen;
import com.ticketwar.backend.bookingops.repository.BookingOpsApprovalRequestRepository;
import com.ticketwar.backend.bookingops.repository.BookingOpsCsvJobRepository;
import com.ticketwar.backend.bookingops.repository.BookingOpsNoticeRepository;
import com.ticketwar.backend.game.entity.Game;
import com.ticketwar.backend.game.entity.GameStatus;
import com.ticketwar.backend.game.exception.GameErrorCode;
import com.ticketwar.backend.game.repository.GameRepository;
import com.ticketwar.backend.global.exception.BusinessException;
import com.ticketwar.backend.global.exception.CommonErrorCode;
import com.ticketwar.backend.reservation.service.ReservationPolicyService;
import com.ticketwar.backend.reservation.service.ReservationPolicySnapshot;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class BookingOpsGovernanceService {

  private static final long PRESALE_OPEN_LEAD_DAYS = 1;
  private static final long EARLY_PRESALE_OPEN_LEAD_DAYS = 2;
  private static final int MAX_CSV_PREVIEW_ROWS = 50;
  private static final TypeReference<CsvPreviewPayload> CSV_PREVIEW_TYPE = new TypeReference<>() {};

  private final GameRepository gameRepository;
  private final ReservationPolicyService reservationPolicyService;
  private final BookingOpsNoticeRepository noticeRepository;
  private final BookingOpsApprovalRequestRepository approvalRequestRepository;
  private final BookingOpsCsvJobRepository csvJobRepository;
  private final AdminAuditLogService adminAuditLogService;
  private final ObjectMapper objectMapper;
  private final Clock clock;

  public BookingOpsGovernanceService(
      GameRepository gameRepository,
      ReservationPolicyService reservationPolicyService,
      BookingOpsNoticeRepository noticeRepository,
      BookingOpsApprovalRequestRepository approvalRequestRepository,
      BookingOpsCsvJobRepository csvJobRepository,
      AdminAuditLogService adminAuditLogService,
      ObjectMapper objectMapper,
      Clock clock) {
    this.gameRepository = gameRepository;
    this.reservationPolicyService = reservationPolicyService;
    this.noticeRepository = noticeRepository;
    this.approvalRequestRepository = approvalRequestRepository;
    this.csvJobRepository = csvJobRepository;
    this.adminAuditLogService = adminAuditLogService;
    this.objectMapper = objectMapper;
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
    CsvPreviewPayload payload = parseCsv(request.content());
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
    StringBuilder builder = new StringBuilder();
    builder.append(String.join(",", payload.headers())).append(",valid,error\n");
    for (AdminCsvRowPreviewDto row : payload.previewRows()) {
      builder
          .append(String.join(",", row.values()))
          .append(",")
          .append(row.valid())
          .append(",")
          .append(row.error() == null ? "" : row.error().replace(",", " "))
          .append("\n");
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

  private CsvPreviewPayload parseCsv(String content) {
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

    List<AdminCsvRowPreviewDto> rows = new ArrayList<>();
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
      if (rows.size() < MAX_CSV_PREVIEW_ROWS) {
        rows.add(new AdminCsvRowPreviewDto(i + 1, values, valid, error));
      }
    }
    return new CsvPreviewPayload(headers, rows, lines.size() - 1, validRows, invalidRows);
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
        job.getCreatedAt());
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

  private <T extends Enum<T>> T parseEnum(Class<T> enumType, String value) {
    try {
      return Enum.valueOf(enumType, normalizeRequired(value, "필수 값입니다.").toUpperCase(Locale.ROOT));
    } catch (IllegalArgumentException exception) {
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
      List<AdminCsvRowPreviewDto> previewRows,
      int totalRows,
      int validRows,
      int invalidRows) {}
}

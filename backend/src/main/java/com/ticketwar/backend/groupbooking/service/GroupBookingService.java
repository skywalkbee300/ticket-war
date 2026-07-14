package com.ticketwar.backend.groupbooking.service;

import com.ticketwar.backend.admin.audit.service.AdminAuditLogService;
import com.ticketwar.backend.booking.entity.BookingAudienceType;
import com.ticketwar.backend.booking.entity.BookingChannel;
import com.ticketwar.backend.game.entity.Game;
import com.ticketwar.backend.game.entity.GameStatus;
import com.ticketwar.backend.game.entity.Seat;
import com.ticketwar.backend.game.entity.SeatStatus;
import com.ticketwar.backend.game.repository.GameRepository;
import com.ticketwar.backend.game.repository.SeatRepository;
import com.ticketwar.backend.global.exception.BusinessException;
import com.ticketwar.backend.global.exception.CommonErrorCode;
import com.ticketwar.backend.groupbooking.dto.AdminGroupBookingActionReasonRequestDto;
import com.ticketwar.backend.groupbooking.dto.AdminGroupBookingAssignRequestDto;
import com.ticketwar.backend.groupbooking.dto.AdminGroupBookingBlockExtendRequestDto;
import com.ticketwar.backend.groupbooking.dto.AdminGroupBookingBlockRequestDto;
import com.ticketwar.backend.groupbooking.dto.AdminGroupBookingRecommendationOptionDto;
import com.ticketwar.backend.groupbooking.dto.AdminGroupBookingRecommendationResponseDto;
import com.ticketwar.backend.groupbooking.dto.AdminGroupBookingSeatCandidateDto;
import com.ticketwar.backend.groupbooking.dto.GroupBookingCreateRequestDto;
import com.ticketwar.backend.groupbooking.dto.GroupBookingListResponseDto;
import com.ticketwar.backend.groupbooking.dto.GroupBookingResponseDto;
import com.ticketwar.backend.groupbooking.entity.GroupBookingRequest;
import com.ticketwar.backend.groupbooking.entity.GroupBookingRequestStatus;
import com.ticketwar.backend.groupbooking.exception.GroupBookingErrorCode;
import com.ticketwar.backend.groupbooking.repository.GroupBookingRequestRepository;
import com.ticketwar.backend.integration.payment.PaymentTicketPort;
import com.ticketwar.backend.payment.entity.Payment;
import com.ticketwar.backend.payment.repository.PaymentRepository;
import com.ticketwar.backend.reservation.entity.Reservation;
import com.ticketwar.backend.reservation.entity.ReservationStatus;
import com.ticketwar.backend.reservation.repository.ReservationRepository;
import com.ticketwar.backend.specialbooking.dto.AdminSpecialBookingCreateRequestDto;
import com.ticketwar.backend.specialbooking.dto.AdminSpecialBookingResponseDto;
import com.ticketwar.backend.specialbooking.service.SpecialBookingService;
import com.ticketwar.backend.user.repository.UserRepository;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class GroupBookingService {

  private static final int DEFAULT_GROUP_PAYMENT_REQUEST_MINUTES = 120;
  private static final int MAX_RECOMMENDATION_OPTIONS = 3;
  private static final List<ReservationStatus> ACTIVE_SEAT_STATUSES =
      List.of(
          ReservationStatus.HOLDING,
          ReservationStatus.PAYMENT_PENDING,
          ReservationStatus.CONFIRMED);

  private final GroupBookingRequestRepository groupBookingRequestRepository;
  private final GameRepository gameRepository;
  private final SeatRepository seatRepository;
  private final UserRepository userRepository;
  private final ReservationRepository reservationRepository;
  private final PaymentRepository paymentRepository;
  private final SpecialBookingService specialBookingService;
  private final PaymentTicketPort paymentTicketPort;
  private final AdminAuditLogService adminAuditLogService;
  private final Clock clock;

  public GroupBookingService(
      GroupBookingRequestRepository groupBookingRequestRepository,
      GameRepository gameRepository,
      SeatRepository seatRepository,
      UserRepository userRepository,
      ReservationRepository reservationRepository,
      PaymentRepository paymentRepository,
      SpecialBookingService specialBookingService,
      PaymentTicketPort paymentTicketPort,
      AdminAuditLogService adminAuditLogService,
      Clock clock) {
    this.groupBookingRequestRepository = groupBookingRequestRepository;
    this.gameRepository = gameRepository;
    this.seatRepository = seatRepository;
    this.userRepository = userRepository;
    this.reservationRepository = reservationRepository;
    this.paymentRepository = paymentRepository;
    this.specialBookingService = specialBookingService;
    this.paymentTicketPort = paymentTicketPort;
    this.adminAuditLogService = adminAuditLogService;
    this.clock = clock;
  }

  public GroupBookingResponseDto createRequest(Long userId, GroupBookingCreateRequestDto request) {
    validateUserId(userId);
    Game game =
        gameRepository
            .findById(request.gameId())
            .orElseThrow(() -> new BusinessException(CommonErrorCode.NOT_FOUND));
    validateGameAvailableForGroupBooking(game);

    GroupBookingRequest saved =
        groupBookingRequestRepository.save(
            GroupBookingRequest.create(
                userId,
                game,
                request.requestedSeatCount(),
                normalize(request.preferredSection()),
                request.preferredGrade(),
                request.budgetPerSeat(),
                request.contactName().trim(),
                request.contactPhone().trim(),
                normalize(request.memo())));
    return toResponse(saved);
  }

  @Transactional(readOnly = true)
  public GroupBookingListResponseDto getMyRequests(Long userId) {
    validateUserId(userId);
    return new GroupBookingListResponseDto(
        groupBookingRequestRepository.findByUserIdOrderByIdDesc(userId).stream()
            .map(this::toResponse)
            .toList());
  }

  @Transactional(readOnly = true)
  public GroupBookingResponseDto getMyRequest(Long userId, Long requestId) {
    validateUserId(userId);
    return groupBookingRequestRepository
        .findByIdAndUserId(requestId, userId)
        .map(this::toResponse)
        .orElseThrow(() -> new BusinessException(GroupBookingErrorCode.GROUP_BOOKING_NOT_FOUND));
  }

  public GroupBookingResponseDto cancelMyRequest(Long userId, Long requestId, String reason) {
    validateUserId(userId);
    GroupBookingRequest request =
        groupBookingRequestRepository
            .findByIdForUpdate(requestId)
            .orElseThrow(
                () -> new BusinessException(GroupBookingErrorCode.GROUP_BOOKING_NOT_FOUND));
    if (!request.getUserId().equals(userId)) {
      throw new BusinessException(GroupBookingErrorCode.GROUP_BOOKING_NOT_FOUND);
    }
    validateRequestedState(request);
    request.cancel(normalizeRequired(reason), now());
    return toResponse(request);
  }

  @Transactional(readOnly = true)
  public GroupBookingListResponseDto getAdminRequests(
      Long gameId, GroupBookingRequestStatus status, Long userId) {
    return new GroupBookingListResponseDto(
        groupBookingRequestRepository.searchAdmin(gameId, status, userId).stream()
            .map(this::toResponse)
            .toList());
  }

  @Transactional(readOnly = true)
  public GroupBookingResponseDto getAdminRequest(Long requestId) {
    return groupBookingRequestRepository
        .findById(requestId)
        .map(this::toResponse)
        .orElseThrow(() -> new BusinessException(GroupBookingErrorCode.GROUP_BOOKING_NOT_FOUND));
  }

  public GroupBookingResponseDto rejectAdminRequest(
      Long adminId, String actorRole, Long requestId, String reason) {
    validateAdminId(adminId);
    GroupBookingRequest request = lockRequest(requestId);
    validateRequestedState(request);
    String normalizedReason = normalizeRequired(reason);

    request.reject(normalizedReason, now());
    recordAudit(adminId, actorRole, "GROUP_BOOKING_REJECTED", request, normalizedReason);
    return toResponse(request);
  }

  public GroupBookingResponseDto assignAdminRequest(
      Long adminId,
      String actorRole,
      Long requestId,
      AdminGroupBookingAssignRequestDto assignRequest) {
    validateAdminId(adminId);
    GroupBookingRequest request = lockRequest(requestId);
    validateRequestedState(request);
    validateGameAvailableForGroupBooking(request.getGame());
    List<Long> seatIds = normalizeSeatIds(assignRequest.seatIds());
    if (seatIds.size() != request.getRequestedSeatCount()) {
      throw new BusinessException(GroupBookingErrorCode.GROUP_BOOKING_SEAT_COUNT_MISMATCH);
    }

    String reason = normalizeRequired(assignRequest.reason());
    List<AdminSpecialBookingResponseDto> bookings =
        seatIds.stream()
            .map(
                seatId ->
                    specialBookingService.createSpecialBooking(
                        adminId,
                        actorRole,
                        new AdminSpecialBookingCreateRequestDto(
                            request.getGame().getId(),
                            seatId,
                            request.getUserId(),
                            BookingChannel.GROUP_BOOKING,
                            assignRequest.price(),
                            reason)))
            .toList();

    request.confirmAssignment(
        adminId,
        bookings.stream().map(AdminSpecialBookingResponseDto::reservationId).toList(),
        now());
    recordAudit(adminId, actorRole, "GROUP_BOOKING_ASSIGNED", request, reason);
    return toResponse(request);
  }

  @Transactional(readOnly = true)
  public AdminGroupBookingRecommendationResponseDto recommendAdminRequest(Long requestId) {
    GroupBookingRequest request =
        groupBookingRequestRepository
            .findById(requestId)
            .orElseThrow(
                () -> new BusinessException(GroupBookingErrorCode.GROUP_BOOKING_NOT_FOUND));
    validateGameAvailableForGroupBooking(request.getGame());
    List<Seat> availableSeats = findRecommendableSeats(request, true);
    List<AdminGroupBookingRecommendationOptionDto> options =
        buildRecommendationOptions(request, availableSeats);
    if (options.size() < MAX_RECOMMENDATION_OPTIONS) {
      List<Seat> fallbackSeats = findRecommendableSeats(request, false);
      options = mergeOptions(options, buildRecommendationOptions(request, fallbackSeats));
    }
    return new AdminGroupBookingRecommendationResponseDto(
        request.getId(),
        request.getRequestedSeatCount(),
        options.stream().limit(MAX_RECOMMENDATION_OPTIONS).toList());
  }

  public GroupBookingResponseDto blockAdminRequest(
      Long adminId,
      String actorRole,
      Long requestId,
      AdminGroupBookingBlockRequestDto blockRequest) {
    validateAdminId(adminId);
    GroupBookingRequest request = lockRequest(requestId);
    validateRequestedState(request);
    validateGameAvailableForGroupBooking(request.getGame());
    List<Long> seatIds = normalizeSeatIds(blockRequest.seatIds());
    if (seatIds.size() != request.getRequestedSeatCount()) {
      throw new BusinessException(GroupBookingErrorCode.GROUP_BOOKING_SEAT_COUNT_MISMATCH);
    }
    String reason = normalizeRequired(blockRequest.reason());
    OffsetDateTime now = now();
    OffsetDateTime expiresAt =
        now.plusMinutes(resolveExpiresInMinutes(blockRequest.expiresInMinutes()));
    Integer price = blockRequest.price();
    List<Reservation> reservations = new ArrayList<>();

    for (Long seatId : seatIds.stream().sorted().toList()) {
      Seat seat =
          seatRepository
              .findByIdForUpdate(seatId)
              .orElseThrow(
                  () ->
                      new BusinessException(
                          GroupBookingErrorCode.GROUP_BOOKING_SEAT_NOT_AVAILABLE));
      validateSeatForGroupRequest(request, seat);
      seat.markHeld();
      reservations.add(
          reservationRepository.save(
              new Reservation(
                  request.getUserId(),
                  request.getGame(),
                  seat,
                  ReservationStatus.HOLDING,
                  expiresAt,
                  BookingChannel.GROUP_BOOKING,
                  BookingAudienceType.GROUP_BOOKING_MANAGER,
                  resolvePrice(price, seat))));
    }

    request.assignBlock(
        adminId, reservations.stream().map(Reservation::getId).toList(), now, expiresAt);
    recordAudit(adminId, actorRole, "GROUP_BOOKING_BLOCKED", request, reason);
    return toResponse(request);
  }

  public GroupBookingResponseDto extendAdminBlock(
      Long adminId,
      String actorRole,
      Long requestId,
      AdminGroupBookingBlockExtendRequestDto extendRequest) {
    validateAdminId(adminId);
    GroupBookingRequest request = lockRequest(requestId);
    validateAssignedState(request);
    String reason = normalizeRequired(extendRequest.reason());
    OffsetDateTime expiresAt =
        now().plusMinutes(resolveExpiresInMinutes(extendRequest.expiresInMinutes()));
    for (Reservation reservation : lockAssignedReservations(request)) {
      reservation.extendHoldUntil(expiresAt);
    }
    request.extendBlock(expiresAt);
    recordAudit(adminId, actorRole, "GROUP_BOOKING_BLOCK_EXTENDED", request, reason);
    return toResponse(request);
  }

  public GroupBookingResponseDto releaseAdminBlock(
      Long adminId,
      String actorRole,
      Long requestId,
      AdminGroupBookingActionReasonRequestDto releaseRequest) {
    validateAdminId(adminId);
    GroupBookingRequest request = lockRequest(requestId);
    validateAssignedState(request);
    String reason = normalizeRequired(releaseRequest.reason());
    releaseAssignedReservations(request, false);
    request.releaseBlock();
    recordAudit(adminId, actorRole, "GROUP_BOOKING_BLOCK_RELEASED", request, reason);
    return toResponse(request);
  }

  public GroupBookingResponseDto confirmAdminPayment(
      Long adminId,
      String actorRole,
      Long requestId,
      AdminGroupBookingActionReasonRequestDto confirmRequest) {
    validateAdminId(adminId);
    GroupBookingRequest request = lockRequest(requestId);
    validateAssignedState(request);
    String reason = normalizeRequired(confirmRequest.reason());
    OffsetDateTime now = now();
    if (request.getExpiresAt() != null && !request.getExpiresAt().isAfter(now)) {
      expireAssignedRequest(request, now);
      throw new BusinessException(GroupBookingErrorCode.GROUP_BOOKING_INVALID_STATE);
    }

    List<Long> reservationIds = new ArrayList<>();
    for (Reservation reservation : lockAssignedReservations(request)) {
      reservation.markPaymentPending();
      reservation.confirm();
      reservation.getSeat().markBooked();
      Payment payment =
          paymentRepository.save(
              new Payment(
                  reservation,
                  generatePaymentRequestId(),
                  generateIdempotencyKey(reservation),
                  reservation.getPriceSnapshot()));
      payment.markSuccess();
      paymentTicketPort.issueForPaymentSuccess(payment);
      reservationIds.add(reservation.getId());
    }
    request.confirmAssignment(adminId, reservationIds, now);
    recordAudit(adminId, actorRole, "GROUP_BOOKING_PAYMENT_CONFIRMED", request, reason);
    return toResponse(request);
  }

  public int expireAssignedPaymentRequests() {
    OffsetDateTime now = now();
    int expiredCount = 0;
    for (Long requestId : groupBookingRequestRepository.findExpiredAssignedRequestIds(now)) {
      GroupBookingRequest request = lockRequest(requestId);
      if (request.getStatus() != GroupBookingRequestStatus.ASSIGNED
          || request.getExpiresAt() == null
          || request.getExpiresAt().isAfter(now)) {
        continue;
      }
      expireAssignedRequest(request, now);
      recordAudit(null, "SYSTEM", "GROUP_BOOKING_PAYMENT_EXPIRED", request, "단체 결제 요청 만료");
      expiredCount++;
    }
    return expiredCount;
  }

  private GroupBookingRequest lockRequest(Long requestId) {
    return groupBookingRequestRepository
        .findByIdForUpdate(requestId)
        .orElseThrow(() -> new BusinessException(GroupBookingErrorCode.GROUP_BOOKING_NOT_FOUND));
  }

  private void validateRequestedState(GroupBookingRequest request) {
    if (request.getStatus() != GroupBookingRequestStatus.REQUESTED) {
      throw new BusinessException(GroupBookingErrorCode.GROUP_BOOKING_INVALID_STATE);
    }
  }

  private void validateAssignedState(GroupBookingRequest request) {
    if (request.getStatus() != GroupBookingRequestStatus.ASSIGNED) {
      throw new BusinessException(GroupBookingErrorCode.GROUP_BOOKING_INVALID_STATE);
    }
  }

  private void validateGameAvailableForGroupBooking(Game game) {
    if (game.getStatus() == GameStatus.CANCELED
        || game.getStartsAt() == null
        || !game.getStartsAt().isAfter(now())) {
      throw new BusinessException(GroupBookingErrorCode.GROUP_BOOKING_GAME_NOT_AVAILABLE);
    }
  }

  private void validateUserId(Long userId) {
    if (userId == null || !userRepository.existsById(userId)) {
      throw new BusinessException(CommonErrorCode.UNAUTHORIZED);
    }
  }

  private void validateAdminId(Long adminId) {
    if (adminId == null) {
      throw new BusinessException(CommonErrorCode.UNAUTHORIZED);
    }
  }

  private List<Long> normalizeSeatIds(List<Long> seatIds) {
    if (seatIds == null || seatIds.isEmpty()) {
      throw new BusinessException(CommonErrorCode.INVALID_REQUEST);
    }
    boolean hasInvalidSeatId = seatIds.stream().anyMatch(seatId -> seatId == null || seatId <= 0);
    if (hasInvalidSeatId || seatIds.stream().distinct().count() != seatIds.size()) {
      throw new BusinessException(CommonErrorCode.INVALID_REQUEST);
    }
    return List.copyOf(new LinkedHashSet<>(seatIds));
  }

  private List<Seat> findRecommendableSeats(
      GroupBookingRequest request, boolean respectPreferences) {
    return seatRepository
        .findAllByGameIdOrderBySectionAscRowLabelAscSeatNumberAsc(request.getGame().getId())
        .stream()
        .filter(seat -> seat.getStatus() == SeatStatus.AVAILABLE)
        .filter(
            seat ->
                !reservationRepository.existsBySeatIdAndStatuses(
                    seat.getId(), ACTIVE_SEAT_STATUSES))
        .filter(
            seat ->
                !respectPreferences
                    || request.getPreferredSection() == null
                    || request.getPreferredSection().equals(seat.getSection()))
        .filter(
            seat ->
                !respectPreferences
                    || request.getPreferredGrade() == null
                    || request.getPreferredGrade() == seat.getGrade())
        .filter(
            seat ->
                request.getBudgetPerSeat() == null || seat.getPrice() <= request.getBudgetPerSeat())
        .sorted(seatComparator())
        .toList();
  }

  private List<AdminGroupBookingRecommendationOptionDto> buildRecommendationOptions(
      GroupBookingRequest request, List<Seat> seats) {
    if (seats.isEmpty()) {
      return List.of();
    }
    int requestedSeatCount = request.getRequestedSeatCount();
    List<AdminGroupBookingRecommendationOptionDto> options = new ArrayList<>();
    Map<String, List<Seat>> byRow =
        seats.stream()
            .collect(Collectors.groupingBy(this::rowKey, LinkedHashMap::new, Collectors.toList()));

    for (List<Seat> rowSeats : byRow.values()) {
      List<Seat> consecutive = findConsecutiveSeats(rowSeats, requestedSeatCount);
      if (consecutive.size() == requestedSeatCount) {
        options.add(toRecommendationOption("연속 좌석 추천", false, consecutive));
      }
      if (options.size() >= MAX_RECOMMENDATION_OPTIONS) {
        return options;
      }
    }

    if (seats.size() >= requestedSeatCount) {
      options.add(
          toRecommendationOption(
              "분할 좌석 추천", true, seats.stream().limit(requestedSeatCount).toList()));
    }
    return options;
  }

  private List<AdminGroupBookingRecommendationOptionDto> mergeOptions(
      List<AdminGroupBookingRecommendationOptionDto> first,
      List<AdminGroupBookingRecommendationOptionDto> second) {
    List<AdminGroupBookingRecommendationOptionDto> merged = new ArrayList<>(first);
    Set<String> seenSeatIds =
        first.stream()
            .map(
                option ->
                    option.seats().stream()
                        .map(AdminGroupBookingSeatCandidateDto::seatId)
                        .map(String::valueOf)
                        .collect(Collectors.joining(",")))
            .collect(Collectors.toSet());
    for (AdminGroupBookingRecommendationOptionDto option : second) {
      String key =
          option.seats().stream()
              .map(AdminGroupBookingSeatCandidateDto::seatId)
              .map(String::valueOf)
              .collect(Collectors.joining(","));
      if (seenSeatIds.add(key)) {
        merged.add(option);
      }
      if (merged.size() >= MAX_RECOMMENDATION_OPTIONS) {
        break;
      }
    }
    return merged;
  }

  private List<Seat> findConsecutiveSeats(List<Seat> rowSeats, int requestedSeatCount) {
    List<Seat> sorted = rowSeats.stream().sorted(seatComparator()).toList();
    List<Seat> run = new ArrayList<>();
    Integer previousSeatNumber = null;
    for (Seat seat : sorted) {
      if (previousSeatNumber == null || seat.getSeatNumber().equals(previousSeatNumber + 1)) {
        run.add(seat);
      } else {
        run = new ArrayList<>(List.of(seat));
      }
      if (run.size() == requestedSeatCount) {
        return List.copyOf(run);
      }
      previousSeatNumber = seat.getSeatNumber();
    }
    return List.of();
  }

  private AdminGroupBookingRecommendationOptionDto toRecommendationOption(
      String summary, boolean split, List<Seat> seats) {
    String optionId =
        seats.stream().map(Seat::getId).map(String::valueOf).collect(Collectors.joining("-"));
    return new AdminGroupBookingRecommendationOptionDto(
        optionId,
        summary,
        split,
        seats.stream().mapToInt(Seat::getPrice).sum(),
        seats.stream().map(this::toSeatCandidate).toList());
  }

  private AdminGroupBookingSeatCandidateDto toSeatCandidate(Seat seat) {
    return new AdminGroupBookingSeatCandidateDto(
        seat.getId(),
        seat.getSection(),
        seat.getRowLabel(),
        seat.getSeatNumber(),
        seat.getGrade().name(),
        seat.getPrice());
  }

  private Comparator<Seat> seatComparator() {
    return Comparator.comparing(Seat::getSection)
        .thenComparing(Seat::getRowLabel)
        .thenComparing(Seat::getSeatNumber);
  }

  private String rowKey(Seat seat) {
    return seat.getSection() + ":" + seat.getRowLabel();
  }

  private void validateSeatForGroupRequest(GroupBookingRequest request, Seat seat) {
    if (!seat.getGame().getId().equals(request.getGame().getId())) {
      throw new BusinessException(GroupBookingErrorCode.GROUP_BOOKING_SEAT_NOT_AVAILABLE);
    }
    if (seat.getStatus() != SeatStatus.AVAILABLE
        || reservationRepository.existsBySeatIdAndStatuses(seat.getId(), ACTIVE_SEAT_STATUSES)) {
      throw new BusinessException(GroupBookingErrorCode.GROUP_BOOKING_SEAT_NOT_AVAILABLE);
    }
  }

  private int resolveExpiresInMinutes(Integer expiresInMinutes) {
    return expiresInMinutes == null ? DEFAULT_GROUP_PAYMENT_REQUEST_MINUTES : expiresInMinutes;
  }

  private Integer resolvePrice(Integer requestedPrice, Seat seat) {
    return requestedPrice == null ? seat.getPrice() : requestedPrice;
  }

  private List<Reservation> lockAssignedReservations(GroupBookingRequest request) {
    List<Long> reservationIds = parseReservationIds(request.getAssignedReservationIds());
    if (reservationIds.isEmpty()) {
      throw new BusinessException(GroupBookingErrorCode.GROUP_BOOKING_INVALID_STATE);
    }
    return reservationIds.stream()
        .sorted()
        .map(
            reservationId ->
                reservationRepository
                    .findByIdForUpdate(reservationId)
                    .orElseThrow(
                        () ->
                            new BusinessException(
                                GroupBookingErrorCode.GROUP_BOOKING_INVALID_STATE)))
        .toList();
  }

  private void releaseAssignedReservations(GroupBookingRequest request, boolean expire) {
    for (Reservation reservation : lockAssignedReservations(request)) {
      if (reservation.getStatus() != ReservationStatus.HOLDING
          && reservation.getStatus() != ReservationStatus.PAYMENT_PENDING) {
        continue;
      }
      if (expire) {
        reservation.expire();
      } else {
        reservation.cancel();
      }
      if (reservation.getSeat().getStatus() == SeatStatus.HELD) {
        reservation.getSeat().markAvailable();
      }
    }
  }

  private void expireAssignedRequest(GroupBookingRequest request, OffsetDateTime now) {
    releaseAssignedReservations(request, true);
    request.expireBlock(now);
  }

  private String generatePaymentRequestId() {
    return "pay_group_" + UUID.randomUUID().toString().replace("-", "");
  }

  private String generateIdempotencyKey(Reservation reservation) {
    return "group:" + reservation.getId() + ":" + UUID.randomUUID().toString().replace("-", "");
  }

  private String normalize(String value) {
    if (value == null || value.isBlank()) {
      return null;
    }
    return value.trim();
  }

  private String normalizeRequired(String value) {
    if (value == null || value.isBlank()) {
      throw new BusinessException(CommonErrorCode.INVALID_REQUEST);
    }
    return value.trim();
  }

  private GroupBookingResponseDto toResponse(GroupBookingRequest request) {
    Game game = request.getGame();
    return new GroupBookingResponseDto(
        request.getId(),
        request.getUserId(),
        game.getId(),
        game.getHomeTeam(),
        game.getAwayTeam(),
        game.getStartsAt(),
        game.getStadiumName(),
        request.getRequestedSeatCount(),
        request.getPreferredSection(),
        request.getPreferredGrade() == null ? null : request.getPreferredGrade().name(),
        request.getBudgetPerSeat(),
        request.getContactName(),
        request.getContactPhone(),
        request.getMemo(),
        request.getStatus().name(),
        parseReservationIds(request.getAssignedReservationIds()),
        request.getAssignedAt(),
        request.getAssignedByAdminId(),
        request.getExpiresAt(),
        request.getRejectedAt(),
        request.getRejectionReason(),
        request.getCanceledAt(),
        request.getCancelReason(),
        request.getCreatedAt());
  }

  private List<Long> parseReservationIds(String value) {
    if (value == null || value.isBlank()) {
      return List.of();
    }
    return Arrays.stream(value.split(","))
        .map(String::trim)
        .filter(token -> !token.isBlank())
        .map(Long::valueOf)
        .toList();
  }

  private void recordAudit(
      Long adminId, String actorRole, String action, GroupBookingRequest request, String reason) {
    adminAuditLogService.record(
        adminId,
        actorRole,
        action,
        "GROUP_BOOKING_REQUEST",
        String.valueOf(request.getId()),
        reason,
        BookingChannel.GROUP_BOOKING.name(),
        "GAME",
        String.valueOf(request.getGame().getId()));
  }

  private OffsetDateTime now() {
    return OffsetDateTime.now(clock);
  }
}

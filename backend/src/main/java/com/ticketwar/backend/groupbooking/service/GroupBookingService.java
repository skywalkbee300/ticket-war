package com.ticketwar.backend.groupbooking.service;

import com.ticketwar.backend.admin.audit.service.AdminAuditLogService;
import com.ticketwar.backend.booking.entity.BookingChannel;
import com.ticketwar.backend.game.entity.Game;
import com.ticketwar.backend.game.entity.GameStatus;
import com.ticketwar.backend.game.repository.GameRepository;
import com.ticketwar.backend.global.exception.BusinessException;
import com.ticketwar.backend.global.exception.CommonErrorCode;
import com.ticketwar.backend.groupbooking.dto.AdminGroupBookingAssignRequestDto;
import com.ticketwar.backend.groupbooking.dto.GroupBookingCreateRequestDto;
import com.ticketwar.backend.groupbooking.dto.GroupBookingListResponseDto;
import com.ticketwar.backend.groupbooking.dto.GroupBookingResponseDto;
import com.ticketwar.backend.groupbooking.entity.GroupBookingRequest;
import com.ticketwar.backend.groupbooking.entity.GroupBookingRequestStatus;
import com.ticketwar.backend.groupbooking.exception.GroupBookingErrorCode;
import com.ticketwar.backend.groupbooking.repository.GroupBookingRequestRepository;
import com.ticketwar.backend.specialbooking.dto.AdminSpecialBookingCreateRequestDto;
import com.ticketwar.backend.specialbooking.dto.AdminSpecialBookingResponseDto;
import com.ticketwar.backend.specialbooking.service.SpecialBookingService;
import com.ticketwar.backend.user.repository.UserRepository;
import java.time.OffsetDateTime;
import java.util.Arrays;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class GroupBookingService {

  private final GroupBookingRequestRepository groupBookingRequestRepository;
  private final GameRepository gameRepository;
  private final UserRepository userRepository;
  private final SpecialBookingService specialBookingService;
  private final AdminAuditLogService adminAuditLogService;

  public GroupBookingService(
      GroupBookingRequestRepository groupBookingRequestRepository,
      GameRepository gameRepository,
      UserRepository userRepository,
      SpecialBookingService specialBookingService,
      AdminAuditLogService adminAuditLogService) {
    this.groupBookingRequestRepository = groupBookingRequestRepository;
    this.gameRepository = gameRepository;
    this.userRepository = userRepository;
    this.specialBookingService = specialBookingService;
    this.adminAuditLogService = adminAuditLogService;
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
    request.cancel(normalizeRequired(reason), OffsetDateTime.now());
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

    request.reject(normalizedReason, OffsetDateTime.now());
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
        OffsetDateTime.now());
    recordAudit(adminId, actorRole, "GROUP_BOOKING_ASSIGNED", request, reason);
    return toResponse(request);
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

  private void validateGameAvailableForGroupBooking(Game game) {
    if (game.getStatus() == GameStatus.CANCELED
        || game.getStartsAt() == null
        || !game.getStartsAt().isAfter(OffsetDateTime.now())) {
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
    return List.copyOf(seatIds);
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
}

package com.ticketwar.backend.specialbooking.service;

import com.ticketwar.backend.admin.audit.service.AdminAuditLogService;
import com.ticketwar.backend.booking.entity.BookingAudienceType;
import com.ticketwar.backend.booking.entity.BookingChannel;
import com.ticketwar.backend.game.entity.Game;
import com.ticketwar.backend.game.entity.GameStatus;
import com.ticketwar.backend.game.entity.Seat;
import com.ticketwar.backend.game.entity.SeatStatus;
import com.ticketwar.backend.game.repository.SeatRepository;
import com.ticketwar.backend.game.service.SeasonSeatProtectionPort;
import com.ticketwar.backend.global.exception.BusinessException;
import com.ticketwar.backend.global.exception.CommonErrorCode;
import com.ticketwar.backend.global.security.Role;
import com.ticketwar.backend.integration.payment.PaymentTicketPort;
import com.ticketwar.backend.integration.payment.PaymentTicketResult;
import com.ticketwar.backend.membership.service.MembershipEligibilityService;
import com.ticketwar.backend.payment.entity.Payment;
import com.ticketwar.backend.payment.entity.PaymentStatus;
import com.ticketwar.backend.payment.repository.PaymentRepository;
import com.ticketwar.backend.reservation.entity.Reservation;
import com.ticketwar.backend.reservation.entity.ReservationStatus;
import com.ticketwar.backend.reservation.exception.ReservationErrorCode;
import com.ticketwar.backend.reservation.repository.ReservationRepository;
import com.ticketwar.backend.specialbooking.dto.AdminSpecialBookingCreateRequestDto;
import com.ticketwar.backend.specialbooking.dto.AdminSpecialBookingListResponseDto;
import com.ticketwar.backend.specialbooking.dto.AdminSpecialBookingResponseDto;
import com.ticketwar.backend.specialbooking.exception.SpecialBookingErrorCode;
import com.ticketwar.backend.ticket.service.TicketHistoryProjection;
import com.ticketwar.backend.ticket.service.TicketHistoryProjectionPort;
import com.ticketwar.backend.user.repository.UserRepository;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class SpecialBookingService {

  private static final List<BookingChannel> SPECIAL_CHANNELS =
      List.of(
          BookingChannel.BOX_OFFICE,
          BookingChannel.SEASON_TICKET,
          BookingChannel.INVITATION,
          BookingChannel.ADMIN_HOLD,
          BookingChannel.GROUP_BOOKING);
  private static final List<ReservationStatus> ACTIVE_SEAT_STATUSES =
      List.of(
          ReservationStatus.HOLDING,
          ReservationStatus.PAYMENT_PENDING,
          ReservationStatus.CONFIRMED);

  private final SeatRepository seatRepository;
  private final UserRepository userRepository;
  private final ReservationRepository reservationRepository;
  private final PaymentRepository paymentRepository;
  private final TicketHistoryProjectionPort ticketHistoryProjectionPort;
  private final PaymentTicketPort paymentTicketPort;
  private final AdminAuditLogService adminAuditLogService;
  private final Clock clock;
  private final MembershipEligibilityService membershipEligibilityService;
  private final SeasonSeatProtectionPort seasonSeats;

  public SpecialBookingService(
      SeatRepository seatRepository,
      UserRepository userRepository,
      ReservationRepository reservationRepository,
      PaymentRepository paymentRepository,
      TicketHistoryProjectionPort ticketHistoryProjectionPort,
      PaymentTicketPort paymentTicketPort,
      AdminAuditLogService adminAuditLogService,
      Clock clock,
      MembershipEligibilityService membershipEligibilityService,
      SeasonSeatProtectionPort seasonSeats) {
    this.seatRepository = seatRepository;
    this.userRepository = userRepository;
    this.reservationRepository = reservationRepository;
    this.paymentRepository = paymentRepository;
    this.ticketHistoryProjectionPort = ticketHistoryProjectionPort;
    this.paymentTicketPort = paymentTicketPort;
    this.adminAuditLogService = adminAuditLogService;
    this.clock = clock;
    this.membershipEligibilityService = membershipEligibilityService;
    this.seasonSeats = seasonSeats;
  }

  public AdminSpecialBookingResponseDto createSpecialBooking(
      Long adminId, String actorRole, AdminSpecialBookingCreateRequestDto request) {
    validateAdminId(adminId);
    String reason = normalizeReason(request.reason());
    BookingChannel channel = validateSpecialChannel(request.channel());
    validateUserExists(request.userId());

    Seat seat =
        seatRepository
            .findByIdForUpdate(request.seatId())
            .orElseThrow(() -> new BusinessException(ReservationErrorCode.SEAT_NOT_FOUND));
    Game game = seat.getGame();
    if (!game.getId().equals(request.gameId())) {
      throw new BusinessException(ReservationErrorCode.SEAT_GAME_MISMATCH);
    }
    validateGameAssignable(game);
    validateSeatAssignable(seat);
    Long seasonOwner = seasonSeats.syncAndFindOwners(List.of(seat)).get(seat.getId());
    if (seasonOwner != null
        && (channel != BookingChannel.SEASON_TICKET || !seasonOwner.equals(request.userId())))
      throw new BusinessException(
          CommonErrorCode.INVALID_REQUEST, "시즌권 고정 좌석은 소유자의 시즌권 발권에만 사용할 수 있습니다.");
    if (channel == BookingChannel.SEASON_TICKET
        && membershipEligibilityService.resolveAudienceType(request.userId(), game, now())
            != BookingAudienceType.SEASON_TICKET_HOLDER) {
      throw new BusinessException(CommonErrorCode.INVALID_REQUEST);
    }

    if (channel == BookingChannel.ADMIN_HOLD) {
      return createAdminHold(adminId, actorRole, request, reason, game, seat);
    }
    return createIssuedSpecialBooking(adminId, actorRole, request, reason, game, seat, channel);
  }

  @Transactional(readOnly = true)
  public AdminSpecialBookingListResponseDto getSpecialBookings(
      Long gameId, BookingChannel channel, ReservationStatus status, Long userId) {
    if (channel != null) {
      validateSpecialChannel(channel);
    }

    List<Reservation> reservations =
        reservationRepository.findSpecialBookings(
            SPECIAL_CHANNELS, gameId, channel, status, userId);
    Map<Long, Payment> payments = findLatestPaymentsByReservationId(reservations);
    Map<Long, TicketHistoryProjection> tickets = findLatestTicketsByReservationId(reservations);

    return new AdminSpecialBookingListResponseDto(
        reservations.stream()
            .map(
                reservation ->
                    toResponse(
                        reservation,
                        payments.get(reservation.getId()),
                        tickets.get(reservation.getId())))
            .toList());
  }

  @Transactional(readOnly = true)
  public AdminSpecialBookingResponseDto getSpecialBooking(Long reservationId) {
    Reservation reservation =
        reservationRepository
            .findById(reservationId)
            .orElseThrow(
                () -> new BusinessException(SpecialBookingErrorCode.SPECIAL_BOOKING_NOT_FOUND));
    validateExistingSpecialBooking(reservation);
    Payment payment = findLatestPayment(reservation.getId()).orElse(null);
    TicketHistoryProjection ticket = findLatestTicket(reservation.getId()).orElse(null);
    return toResponse(reservation, payment, ticket);
  }

  public AdminSpecialBookingResponseDto cancelSpecialBooking(
      Long adminId, String actorRole, Long reservationId, String reason) {
    validateAdminId(adminId);
    String normalizedReason = normalizeReason(reason);
    Reservation reservation =
        reservationRepository
            .findByIdForUpdate(reservationId)
            .orElseThrow(
                () -> new BusinessException(SpecialBookingErrorCode.SPECIAL_BOOKING_NOT_FOUND));
    validateExistingSpecialBooking(reservation);
    validateActorCanCancel(actorRole, reservation.getBookingChannel());

    Payment payment = findLatestPayment(reservation.getId()).orElse(null);
    TicketHistoryProjection ticket = findLatestTicket(reservation.getId()).orElse(null);

    if (reservation.getStatus() == ReservationStatus.CANCELLED) {
      return toResponse(reservation, payment, ticket);
    }
    if (ticket != null && "CHECKED_IN".equals(ticket.status())) {
      throw new BusinessException(SpecialBookingErrorCode.SPECIAL_BOOKING_INVALID_STATE);
    }
    if (reservation.getStatus() == ReservationStatus.EXPIRED
        || reservation.getStatus() == ReservationStatus.FAILED) {
      throw new BusinessException(SpecialBookingErrorCode.SPECIAL_BOOKING_INVALID_STATE);
    }

    if (payment != null) {
      paymentTicketPort.cancelIssuedTicketByPayment(payment, normalizedReason, "ADMIN", adminId);
      if (payment.getStatus() != PaymentStatus.CANCELLED) {
        payment.markCancelled(normalizedReason);
      }
    }
    reservation.cancel();
    reservation.getSeat().markAvailable();
    recordAudit(adminId, actorRole, "SPECIAL_BOOKING_CANCELLED", reservation, normalizedReason);
    return toResponse(reservation, payment, findLatestTicket(reservation.getId()).orElse(ticket));
  }

  private AdminSpecialBookingResponseDto createAdminHold(
      Long adminId,
      String actorRole,
      AdminSpecialBookingCreateRequestDto request,
      String reason,
      Game game,
      Seat seat) {
    seat.markAdminHeld();
    Reservation reservation =
        reservationRepository.save(
            new Reservation(
                request.userId(),
                game,
                seat,
                ReservationStatus.HOLDING,
                null,
                BookingChannel.ADMIN_HOLD,
                BookingAudienceType.RESERVED_SEAT_HOLDER,
                resolvePrice(request, seat, BookingChannel.ADMIN_HOLD)));
    recordAudit(adminId, actorRole, "SPECIAL_BOOKING_ADMIN_HELD", reservation, reason);
    return toResponse(reservation, null, null);
  }

  private AdminSpecialBookingResponseDto createIssuedSpecialBooking(
      Long adminId,
      String actorRole,
      AdminSpecialBookingCreateRequestDto request,
      String reason,
      Game game,
      Seat seat,
      BookingChannel channel) {
    Reservation reservation =
        reservationRepository.save(
            new Reservation(
                request.userId(),
                game,
                seat,
                ReservationStatus.PAYMENT_PENDING,
                null,
                channel,
                resolveAudienceType(channel),
                resolvePrice(request, seat, channel)));
    reservation.confirm();
    seat.markBooked();

    Payment payment =
        paymentRepository.save(
            new Payment(
                reservation,
                generatePaymentRequestId(channel),
                generateIdempotencyKey(channel),
                resolveAmount(request, seat, channel)));
    payment.markSuccess();
    PaymentTicketResult ticket = paymentTicketPort.issueForPaymentSuccess(payment);
    recordAudit(adminId, actorRole, "SPECIAL_BOOKING_ISSUED", reservation, reason);
    return toResponse(
        reservation,
        payment,
        new TicketHistoryProjection(
            reservation.getId(), ticket.ticketNumber(), ticket.status(), now(), null, null));
  }

  private void validateSeatAssignable(Seat seat) {
    if (seat.getStatus() != SeatStatus.AVAILABLE) {
      throw new BusinessException(SpecialBookingErrorCode.SPECIAL_BOOKING_SEAT_ALREADY_ASSIGNED);
    }
    if (reservationRepository.existsBySeatIdAndStatuses(seat.getId(), ACTIVE_SEAT_STATUSES)) {
      throw new BusinessException(SpecialBookingErrorCode.SPECIAL_BOOKING_SEAT_ALREADY_ASSIGNED);
    }
  }

  private void validateGameAssignable(Game game) {
    if (game.getStatus() == GameStatus.CANCELED
        || game.getStartsAt() == null
        || !game.getStartsAt().isAfter(now())) {
      throw new BusinessException(SpecialBookingErrorCode.SPECIAL_BOOKING_GAME_NOT_AVAILABLE);
    }
  }

  private void validateUserExists(Long userId) {
    if (userId == null || !userRepository.existsById(userId)) {
      throw new BusinessException(CommonErrorCode.NOT_FOUND);
    }
  }

  private void validateAdminId(Long adminId) {
    if (adminId == null) {
      throw new BusinessException(CommonErrorCode.UNAUTHORIZED);
    }
  }

  private BookingChannel validateSpecialChannel(BookingChannel channel) {
    if (channel == null || !SPECIAL_CHANNELS.contains(channel)) {
      throw new BusinessException(SpecialBookingErrorCode.SPECIAL_BOOKING_CHANNEL_NOT_ALLOWED);
    }
    return channel;
  }

  private void validateExistingSpecialBooking(Reservation reservation) {
    if (!SPECIAL_CHANNELS.contains(reservation.getBookingChannel())) {
      throw new BusinessException(SpecialBookingErrorCode.SPECIAL_BOOKING_NOT_FOUND);
    }
  }

  private void validateActorCanCancel(String actorRole, BookingChannel channel) {
    Role role = parseRole(actorRole);
    if (role == Role.SUPER_ADMIN || role == Role.OPS_ADMIN) {
      return;
    }

    boolean allowed =
        switch (channel) {
          case BOX_OFFICE -> role == Role.BOX_OFFICE_ADMIN || role == Role.PAYMENT_ADMIN;
          case GROUP_BOOKING -> role == Role.PAYMENT_ADMIN;
          case SEASON_TICKET -> role == Role.POLICY_ADMIN || role == Role.SEAT_ADMIN;
          case INVITATION, ADMIN_HOLD -> role == Role.SEAT_ADMIN;
          default -> false;
        };
    if (!allowed) {
      throw new BusinessException(CommonErrorCode.FORBIDDEN);
    }
  }

  private Role parseRole(String actorRole) {
    try {
      return Role.valueOf(actorRole);
    } catch (RuntimeException exception) {
      throw new BusinessException(CommonErrorCode.FORBIDDEN);
    }
  }

  private BookingAudienceType resolveAudienceType(BookingChannel channel) {
    return switch (channel) {
      case SEASON_TICKET -> BookingAudienceType.SEASON_TICKET_HOLDER;
      case INVITATION -> BookingAudienceType.INVITATION_GUEST;
      case GROUP_BOOKING -> BookingAudienceType.GROUP_BOOKING_MANAGER;
      case ADMIN_HOLD -> BookingAudienceType.RESERVED_SEAT_HOLDER;
      default -> BookingAudienceType.GENERAL;
    };
  }

  private Integer resolvePrice(
      AdminSpecialBookingCreateRequestDto request, Seat seat, BookingChannel channel) {
    if (request.price() != null) {
      return request.price();
    }
    if (channel == BookingChannel.INVITATION
        || channel == BookingChannel.SEASON_TICKET
        || channel == BookingChannel.ADMIN_HOLD) {
      return 0;
    }
    return seat.getPrice();
  }

  private Integer resolveAmount(
      AdminSpecialBookingCreateRequestDto request, Seat seat, BookingChannel channel) {
    if (channel == BookingChannel.INVITATION || channel == BookingChannel.SEASON_TICKET) {
      return 0;
    }
    return resolvePrice(request, seat, channel);
  }

  private String normalizeReason(String reason) {
    if (reason == null || reason.isBlank()) {
      throw new BusinessException(CommonErrorCode.INVALID_REQUEST);
    }
    return reason.trim();
  }

  private Map<Long, Payment> findLatestPaymentsByReservationId(List<Reservation> reservations) {
    if (reservations.isEmpty()) {
      return Map.of();
    }
    List<Long> reservationIds = reservations.stream().map(Reservation::getId).toList();
    Map<Long, Payment> payments = new LinkedHashMap<>();
    paymentRepository.findHistoryByReservationIds(reservationIds).stream()
        .forEach(payment -> payments.putIfAbsent(payment.getReservation().getId(), payment));
    return payments;
  }

  private Map<Long, TicketHistoryProjection> findLatestTicketsByReservationId(
      List<Reservation> reservations) {
    if (reservations.isEmpty()) {
      return Map.of();
    }
    List<Long> reservationIds = reservations.stream().map(Reservation::getId).toList();
    Map<Long, TicketHistoryProjection> tickets = new LinkedHashMap<>();
    ticketHistoryProjectionPort.findByReservationIds(reservationIds).stream()
        .forEach(ticket -> tickets.putIfAbsent(ticket.reservationId(), ticket));
    return tickets;
  }

  private Optional<Payment> findLatestPayment(Long reservationId) {
    return paymentRepository.findHistoryByReservationIds(List.of(reservationId)).stream()
        .findFirst();
  }

  private Optional<TicketHistoryProjection> findLatestTicket(Long reservationId) {
    return ticketHistoryProjectionPort.findByReservationIds(List.of(reservationId)).stream()
        .findFirst();
  }

  private AdminSpecialBookingResponseDto toResponse(
      Reservation reservation, Payment payment, TicketHistoryProjection ticket) {
    Seat seat = reservation.getSeat();
    return new AdminSpecialBookingResponseDto(
        reservation.getId(),
        reservation.getStatus().name(),
        payment == null ? null : payment.getId(),
        payment == null ? null : payment.getPaymentRequestId(),
        payment == null ? null : payment.getStatus().name(),
        ticket == null ? null : ticket.ticketNumber(),
        ticket == null ? null : ticket.status(),
        reservation.getGame().getId(),
        seat.getId(),
        reservation.getUserId(),
        reservation.getBookingChannel().name(),
        reservation.getBookingAudienceType().name(),
        reservation.getPriceSnapshot(),
        payment == null ? null : payment.getAmount(),
        seat.getStatus().name(),
        reservation.getHoldExpiresAt(),
        reservation.getConfirmedAt(),
        reservation.getCancelledAt());
  }

  private void recordAudit(
      Long adminId, String actorRole, String action, Reservation reservation, String reason) {
    adminAuditLogService.record(
        adminId,
        actorRole,
        action,
        "SPECIAL_BOOKING",
        String.valueOf(reservation.getId()),
        reason,
        reservation.getBookingChannel().name(),
        "GAME",
        String.valueOf(reservation.getGame().getId()));
  }

  private String generatePaymentRequestId(BookingChannel channel) {
    return "pay_special_"
        + channel.name().toLowerCase(Locale.ROOT)
        + "_"
        + UUID.randomUUID().toString().replace("-", "");
  }

  private String generateIdempotencyKey(BookingChannel channel) {
    return "special:"
        + channel.name().toLowerCase(Locale.ROOT)
        + ":"
        + UUID.randomUUID().toString().replace("-", "");
  }

  private OffsetDateTime now() {
    return OffsetDateTime.now(clock);
  }
}

package com.ticketwar.backend.booking.service;

import com.ticketwar.backend.booking.dto.BookingHistoryItemResponseDto;
import com.ticketwar.backend.booking.dto.BookingHistoryListResponseDto;
import com.ticketwar.backend.booking.dto.BookingHistoryTimelineItemDto;
import com.ticketwar.backend.global.exception.BusinessException;
import com.ticketwar.backend.global.exception.CommonErrorCode;
import com.ticketwar.backend.payment.entity.Payment;
import com.ticketwar.backend.payment.entity.PaymentStatus;
import com.ticketwar.backend.payment.repository.PaymentRepository;
import com.ticketwar.backend.reservation.entity.Reservation;
import com.ticketwar.backend.reservation.entity.ReservationStatus;
import com.ticketwar.backend.reservation.repository.ReservationRepository;
import com.ticketwar.backend.reservation.service.ReservationPolicyService;
import com.ticketwar.backend.reservation.service.ReservationPolicySnapshot;
import com.ticketwar.backend.ticket.service.TicketHistoryProjection;
import com.ticketwar.backend.ticket.service.TicketHistoryProjectionPort;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.time.temporal.TemporalAccessor;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class BookingHistoryService {

  private static final Set<String> ALL_STATUS_FILTERS =
      Set.of("HOLDING", "PAYMENT_PENDING", "CONFIRMED", "CANCELED", "REFUNDED", "EXPIRED");

  private final ReservationRepository reservationRepository;
  private final PaymentRepository paymentRepository;
  private final TicketHistoryProjectionPort ticketHistoryProjectionPort;
  private final ReservationPolicyService reservationPolicyService;
  private final Clock clock;

  public BookingHistoryService(
      ReservationRepository reservationRepository,
      PaymentRepository paymentRepository,
      TicketHistoryProjectionPort ticketHistoryProjectionPort,
      ReservationPolicyService reservationPolicyService,
      Clock clock) {
    this.reservationRepository = reservationRepository;
    this.paymentRepository = paymentRepository;
    this.ticketHistoryProjectionPort = ticketHistoryProjectionPort;
    this.reservationPolicyService = reservationPolicyService;
    this.clock = clock;
  }

  @Transactional(readOnly = true)
  public BookingHistoryListResponseDto getMyBookingHistory(Long userId, String status) {
    if (userId == null) {
      throw new BusinessException(CommonErrorCode.UNAUTHORIZED);
    }

    String normalizedStatus = normalizeStatus(status);
    List<Reservation> reservations = reservationRepository.findHistoryByUserId(userId);
    if (reservations.isEmpty()) {
      return new BookingHistoryListResponseDto(List.of());
    }

    List<Long> reservationIds = reservations.stream().map(Reservation::getId).toList();
    Map<Long, Payment> latestPaymentByReservationId = latestPaymentByReservationId(reservationIds);
    Map<Long, TicketHistoryProjection> ticketByReservationId =
        ticketByReservationId(reservationIds);
    Map<Long, ReservationPolicySnapshot> policyByGameId = new LinkedHashMap<>();
    OffsetDateTime now = OffsetDateTime.now(clock);

    List<BookingHistoryItemResponseDto> items =
        reservations.stream()
            .map(
                reservation -> {
                  Payment payment = latestPaymentByReservationId.get(reservation.getId());
                  TicketHistoryProjection ticket = ticketByReservationId.get(reservation.getId());
                  String bookingStatus = deriveBookingStatus(reservation, payment, ticket);
                  if (normalizedStatus != null && !normalizedStatus.equals(bookingStatus)) {
                    return null;
                  }
                  ReservationPolicySnapshot policy =
                      payment != null && payment.getStatus() == PaymentStatus.SUCCESS
                          ? policyByGameId.computeIfAbsent(
                              reservation.getGame().getId(),
                              ignored ->
                                  reservationPolicyService.resolveForGame(reservation.getGame()))
                          : null;
                  return toItem(reservation, payment, ticket, bookingStatus, policy, now);
                })
            .filter(item -> item != null)
            .toList();

    return new BookingHistoryListResponseDto(items);
  }

  private Map<Long, Payment> latestPaymentByReservationId(List<Long> reservationIds) {
    return paymentRepository.findHistoryByReservationIds(reservationIds).stream()
        .collect(
            Collectors.toMap(
                payment -> payment.getReservation().getId(),
                payment -> payment,
                (first, ignored) -> first,
                LinkedHashMap::new));
  }

  private Map<Long, TicketHistoryProjection> ticketByReservationId(List<Long> reservationIds) {
    return ticketHistoryProjectionPort.findByReservationIds(reservationIds).stream()
        .collect(
            Collectors.toMap(
                TicketHistoryProjection::reservationId,
                ticket -> ticket,
                (first, ignored) -> first,
                LinkedHashMap::new));
  }

  private BookingHistoryItemResponseDto toItem(
      Reservation reservation,
      Payment payment,
      TicketHistoryProjection ticket,
      String bookingStatus,
      ReservationPolicySnapshot policy,
      OffsetDateTime now) {
    OffsetDateTime refundableUntil = null;
    boolean refundable = false;
    if (payment != null && payment.getStatus() == PaymentStatus.SUCCESS && policy != null) {
      refundableUntil =
          reservation
              .getGame()
              .getStartsAt()
              .minusMinutes(policy.cancellationDeadlineMinutesBeforeGame());
      refundable =
          reservation.getStatus() == ReservationStatus.CONFIRMED
              && (ticket == null || !"CANCELLED".equals(ticket.status()))
              && now.isBefore(refundableUntil);
    }

    return new BookingHistoryItemResponseDto(
        reservation.getId(),
        bookingStatus,
        reservation.getGame().getId(),
        reservation.getGame().getStadiumName(),
        reservation.getGame().getHomeTeam(),
        reservation.getGame().getAwayTeam(),
        reservation.getGame().getStartsAt(),
        reservation.getGame().getStatus().name(),
        reservation.getGame().getStatusReason(),
        reservation.getSeat().getId(),
        reservation.getSeat().getSection(),
        reservation.getSeat().getRowLabel(),
        reservation.getSeat().getSeatNumber(),
        reservation.getSeat().getGrade().name(),
        reservation.getSeat().getPrice(),
        reservation.getBookingChannel().name(),
        BookingChannelDisplay.label(reservation.getBookingChannel()),
        BookingChannelDisplay.guide(reservation.getBookingChannel()),
        BookingChannelDisplay.paymentDisplayText(
            reservation.getBookingChannel(), payment == null ? null : payment.getAmount()),
        reservation.getStatus().name(),
        reservation.getHoldExpiresAt(),
        reservation.getCreatedAt(),
        payment == null ? null : payment.getPaymentRequestId(),
        payment == null ? null : payment.getStatus().name(),
        payment == null ? null : payment.getAmount(),
        payment == null ? null : payment.getRequestedAt(),
        payment == null ? null : payment.getRespondedAt(),
        payment == null ? null : payment.getProviderCode(),
        payment == null ? null : payment.getProviderTransactionId(),
        payment == null ? null : payment.getPaymentMethodType().name(),
        payment == null ? null : payment.getPaymentMethodLabel(),
        payment == null ? null : payment.getReceiptNumber(),
        payment == null ? null : payment.getSupplyAmount(),
        payment == null ? null : payment.getVatAmount(),
        payment == null ? null : payment.isCashReceiptRequested(),
        payment == null ? null : payment.isTaxInvoiceRequested(),
        ticket == null ? null : ticket.ticketNumber(),
        ticket == null ? null : ticket.status(),
        ticket == null ? null : ticket.issuedAt(),
        ticket == null ? null : ticket.checkedInAt(),
        refundable,
        refundableUntil,
        actionMessage(bookingStatus, refundable),
        timeline(reservation, payment, ticket));
  }

  private String deriveBookingStatus(
      Reservation reservation, Payment payment, TicketHistoryProjection ticket) {
    if (ticket != null
        && "CANCELLED".equals(ticket.status())
        && payment != null
        && payment.getStatus() == PaymentStatus.CANCELLED) {
      return "REFUNDED";
    }
    if (reservation.getStatus() == ReservationStatus.CANCELLED) {
      return "CANCELED";
    }
    if (reservation.getStatus() == ReservationStatus.EXPIRED) {
      return "EXPIRED";
    }
    if (reservation.getStatus() == ReservationStatus.HOLDING) {
      return "HOLDING";
    }
    if (reservation.getStatus() == ReservationStatus.PAYMENT_PENDING) {
      return "PAYMENT_PENDING";
    }
    if (reservation.getStatus() == ReservationStatus.CONFIRMED) {
      return "CONFIRMED";
    }
    return reservation.getStatus().name();
  }

  private String actionMessage(String bookingStatus, boolean refundable) {
    if (refundable) {
      return "취소/환불 가능 시간이 남아 있습니다.";
    }
    return switch (bookingStatus) {
      case "HOLDING" -> "좌석 선점 중입니다. 결제를 시작해 주세요.";
      case "PAYMENT_PENDING" -> "결제 진행 중입니다. 결제창에서 결과를 완료해 주세요.";
      case "CONFIRMED" -> "티켓 상세에서 QR을 확인할 수 있습니다.";
      case "REFUNDED" -> "취소/환불 처리된 예매입니다.";
      case "CANCELED" -> "취소된 예매입니다.";
      case "EXPIRED" -> "좌석 선점 시간이 만료되었습니다.";
      default -> "예매 상태를 확인해 주세요.";
    };
  }

  private List<BookingHistoryTimelineItemDto> timeline(
      Reservation reservation, Payment payment, TicketHistoryProjection ticket) {
    List<BookingHistoryTimelineItemDto> items = new ArrayList<>();
    addTimeline(items, "RESERVATION_CREATED", "예매가 생성되었습니다.", reservation.getCreatedAt());
    addTimeline(items, "HOLD_EXPIRES", "좌석 선점 만료 예정 시각입니다.", reservation.getHoldExpiresAt());
    if (payment != null) {
      addTimeline(items, "PAYMENT_REQUESTED", "결제 요청이 생성되었습니다.", payment.getRequestedAt());
      if (payment.getRespondedAt() != null) {
        addTimeline(
            items,
            "PAYMENT_" + payment.getStatus().name(),
            paymentTimelineLabel(payment.getStatus()),
            payment.getRespondedAt());
      }
    }
    if (ticket != null) {
      addTimeline(items, "TICKET_ISSUED", "티켓이 발급되었습니다.", ticket.issuedAt());
      addTimeline(items, "TICKET_CHECKED_IN", "티켓 검표가 완료되었습니다.", ticket.checkedInAt());
      addTimeline(items, "TICKET_CANCELLED", "티켓이 취소되었습니다.", ticket.cancelledAt());
    }
    addTimeline(items, "RESERVATION_CONFIRMED", "예약이 확정되었습니다.", reservation.getConfirmedAt());
    addTimeline(items, "RESERVATION_CANCELLED", "예약이 취소되었습니다.", reservation.getCancelledAt());
    return items;
  }

  private String paymentTimelineLabel(PaymentStatus status) {
    return switch (status) {
      case SUCCESS -> "결제가 완료되었습니다.";
      case FAILED -> "결제가 실패했습니다.";
      case CANCELLED -> "결제가 취소되었습니다.";
      case TIMEOUT -> "결제 시간이 초과되었습니다.";
      case READY -> "결제가 대기 중입니다.";
    };
  }

  private void addTimeline(
      List<BookingHistoryTimelineItemDto> items,
      String type,
      String label,
      TemporalAccessor occurredAt) {
    if (occurredAt == null) {
      return;
    }
    items.add(new BookingHistoryTimelineItemDto(type, label, occurredAt.toString()));
  }

  private String normalizeStatus(String status) {
    if (status == null || status.isBlank() || "ALL".equalsIgnoreCase(status.trim())) {
      return null;
    }
    String normalized = status.trim().toUpperCase(Locale.ROOT);
    if ("CANCELLED".equals(normalized)) {
      return "CANCELED";
    }
    if (!ALL_STATUS_FILTERS.contains(normalized)) {
      throw new BusinessException(CommonErrorCode.INVALID_REQUEST);
    }
    return normalized;
  }
}

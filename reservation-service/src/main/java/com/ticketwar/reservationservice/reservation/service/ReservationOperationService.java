package com.ticketwar.reservationservice.reservation.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ticketwar.reservationservice.reservation.domain.ReservationDomainEventType;
import com.ticketwar.reservationservice.reservation.domain.ReservationStatus;
import com.ticketwar.reservationservice.reservation.domain.SeatStatus;
import com.ticketwar.reservationservice.reservation.dto.ReservationDomainEventPayload;
import com.ticketwar.reservationservice.reservation.dto.ReservationOperationRequestDto;
import com.ticketwar.reservationservice.reservation.dto.ReservationOperationResponseDto;
import com.ticketwar.reservationservice.reservation.dto.ReservationPaymentEventRequestDto;
import com.ticketwar.reservationservice.reservation.dto.ReservationPaymentEventResponseDto;
import com.ticketwar.reservationservice.reservation.dto.ReservationSnapshotResponseDto;
import com.ticketwar.reservationservice.reservation.dto.ReservationSnapshotUpsertRequestDto;
import com.ticketwar.reservationservice.reservation.repository.ReservationCommandStore;
import com.ticketwar.reservationservice.reservation.repository.ReservationRecord;
import com.ticketwar.reservationservice.reservation.repository.ReservationUpdateCommand;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.server.ResponseStatusException;

@Service
public class ReservationOperationService {

  private static final String DEFAULT_CANCEL_REASON = "Reservation cancelled";
  private static final String DEFAULT_FAIL_REASON = "Payment failed";

  private final ReservationCommandStore reservationCommandStore;
  private final ObjectMapper objectMapper;
  private final Clock clock;
  private final ReservationHoldLockService holdLockService;

  public ReservationOperationService(
      ReservationCommandStore reservationCommandStore, ObjectMapper objectMapper, Clock clock) {
    this(reservationCommandStore, objectMapper, clock, null);
  }

  @Autowired
  public ReservationOperationService(
      ReservationCommandStore reservationCommandStore,
      ObjectMapper objectMapper,
      Clock clock,
      ReservationHoldLockService holdLockService) {
    this.reservationCommandStore = reservationCommandStore;
    this.objectMapper = objectMapper;
    this.clock = clock;
    this.holdLockService = holdLockService;
  }

  @Transactional(readOnly = true)
  public ReservationSnapshotResponseDto getReservation(Long reservationId) {
    return reservationCommandStore
        .findById(reservationId)
        .map(this::toSnapshot)
        .orElseThrow(
            () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Reservation not found."));
  }

  @Transactional
  public ReservationSnapshotResponseDto syncSnapshot(ReservationSnapshotUpsertRequestDto request) {
    ReservationStatus.from(request.status());
    SeatStatus.from(request.seatStatus());
    return toSnapshot(reservationCommandStore.upsertSnapshot(request, now()));
  }

  @Transactional
  public ReservationOperationResponseDto confirm(
      Long reservationId, ReservationOperationRequestDto request, String traceId) {
    return transition(
        reservationId,
        ReservationStatus.CONFIRMED,
        SeatStatus.BOOKED,
        null,
        normalizeActorType(request),
        traceId,
        null,
        null);
  }

  @Transactional
  public ReservationOperationResponseDto cancel(
      Long reservationId, ReservationOperationRequestDto request, String traceId) {
    return transition(
        reservationId,
        ReservationStatus.CANCELLED,
        SeatStatus.AVAILABLE,
        normalizeReason(request, DEFAULT_CANCEL_REASON),
        normalizeActorType(request),
        traceId,
        null,
        null);
  }

  @Transactional
  public ReservationOperationResponseDto expire(
      Long reservationId, ReservationOperationRequestDto request, String traceId) {
    return transition(
        reservationId,
        ReservationStatus.EXPIRED,
        SeatStatus.AVAILABLE,
        normalizeReason(request, "Reservation hold expired"),
        normalizeActorType(request),
        traceId,
        null,
        null);
  }

  @Transactional
  public ReservationOperationResponseDto releaseHoldForUser(
      Long userId, Long reservationId, String traceId) {
    if (userId == null) {
      throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authenticated user is required.");
    }
    ReservationRecord reservation = findReservationForUpdate(reservationId);
    if (!userId.equals(reservation.userId())) {
      // Do not disclose another user's reservation identifier.
      throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Reservation not found.");
    }
    if (reservation.status() != ReservationStatus.HOLDING
        && reservation.status() != ReservationStatus.PAYMENT_PENDING) {
      throw new ResponseStatusException(HttpStatus.CONFLICT, "Active hold is required.");
    }
    ReservationOperationResponseDto response =
        transitionLocked(
            reservation,
            ReservationStatus.CANCELLED,
            SeatStatus.AVAILABLE,
            "Hold released by user",
            "USER",
            traceId,
            null,
            null);
    releaseHoldLockAfterCommit(reservation);
    return response;
  }

  @Transactional
  public ReservationOperationResponseDto markPaymentPendingForUser(
      Long userId, Long reservationId) {
    if (userId == null) {
      throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authenticated user is required.");
    }
    ReservationRecord reservation = findReservationForUpdate(reservationId);
    if (!userId.equals(reservation.userId())) {
      throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Reservation not found.");
    }
    if (reservation.status() == ReservationStatus.PAYMENT_PENDING) {
      return new ReservationOperationResponseDto(
          reservation.reservationId(),
          reservation.seatId(),
          reservation.status().name(),
          reservation.seatStatus(),
          false,
          true,
          null,
          now());
    }
    if (reservation.status() != ReservationStatus.HOLDING) {
      throw new ResponseStatusException(HttpStatus.CONFLICT, "Active hold is required.");
    }
    OffsetDateTime now = now();
    ReservationRecord updated =
        reservationCommandStore.updateReservation(
            reservation.reservationId(),
            new ReservationUpdateCommand(
                ReservationStatus.PAYMENT_PENDING,
                SeatStatus.HELD.name(),
                reservation.holdExpiresAt(),
                reservation.confirmedAt(),
                reservation.cancelledAt(),
                reservation.failureReason(),
                now));
    return new ReservationOperationResponseDto(
        updated.reservationId(),
        updated.seatId(),
        updated.status().name(),
        updated.seatStatus(),
        true,
        false,
        null,
        now);
  }

  @Transactional
  public ReservationPaymentEventResponseDto handlePaymentEvent(
      ReservationPaymentEventRequestDto request, String traceId) {
    if (request == null || request.reservationId() == null) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Reservation id is required.");
    }
    PaymentEventOutcome outcome = resolvePaymentEventOutcome(request.eventType());
    ReservationOperationResponseDto operationResponse =
        transition(
            request.reservationId(),
            outcome.reservationStatus(),
            outcome.seatStatus(),
            normalizeReason(request.reason(), outcome.defaultReason()),
            "PAYMENT_EVENT",
            traceId,
            request.paymentRequestId(),
            request.paymentId());
    return new ReservationPaymentEventResponseDto(
        request.eventId(),
        request.eventType(),
        request.paymentRequestId(),
        operationResponse.reservationId(),
        operationResponse.status(),
        operationResponse.applied(),
        operationResponse.duplicate(),
        operationResponse.ignoredReason(),
        operationResponse.respondedAt());
  }

  private ReservationOperationResponseDto transition(
      Long reservationId,
      ReservationStatus nextStatus,
      SeatStatus nextSeatStatus,
      String reason,
      String actorType,
      String traceId,
      String sourcePaymentRequestId,
      Long sourcePaymentId) {
    ReservationRecord reservation = findReservationForUpdate(reservationId);
    ReservationOperationResponseDto response =
        transitionLocked(
            reservation,
            nextStatus,
            nextSeatStatus,
            reason,
            actorType,
            traceId,
            sourcePaymentRequestId,
            sourcePaymentId);
    if (nextSeatStatus == SeatStatus.AVAILABLE && response.applied()) {
      releaseHoldLockAfterCommit(reservation);
    }
    return response;
  }

  private ReservationOperationResponseDto transitionLocked(
      ReservationRecord reservation,
      ReservationStatus nextStatus,
      SeatStatus nextSeatStatus,
      String reason,
      String actorType,
      String traceId,
      String sourcePaymentRequestId,
      Long sourcePaymentId) {
    if (!canTransition(reservation.status(), nextStatus)) {
      return ignored(reservation, "FINALIZED_" + reservation.status().name());
    }
    OffsetDateTime now = now();
    ReservationRecord updated =
        reservationCommandStore.updateReservation(
            reservation.reservationId(),
            new ReservationUpdateCommand(
                nextStatus,
                nextSeatStatus.name(),
                null,
                nextStatus == ReservationStatus.CONFIRMED ? now : reservation.confirmedAt(),
                nextStatus == ReservationStatus.CANCELLED ? now : reservation.cancelledAt(),
                nextStatus == ReservationStatus.FAILED ? reason : null,
                now));
    publishDomainEvent(
        updated,
        eventTypeFor(nextStatus),
        reason,
        actorType,
        traceId,
        sourcePaymentRequestId,
        sourcePaymentId);
    return new ReservationOperationResponseDto(
        updated.reservationId(),
        updated.seatId(),
        updated.status().name(),
        updated.seatStatus(),
        true,
        false,
        null,
        now);
  }

  private boolean canTransition(ReservationStatus current, ReservationStatus next) {
    if (current == next) {
      return false;
    }
    if (next == ReservationStatus.CONFIRMED) {
      return current == ReservationStatus.PAYMENT_PENDING;
    }
    if (next == ReservationStatus.FAILED) {
      return current == ReservationStatus.PAYMENT_PENDING;
    }
    if (next == ReservationStatus.CANCELLED) {
      return current == ReservationStatus.HOLDING
          || current == ReservationStatus.PAYMENT_PENDING
          || current == ReservationStatus.CONFIRMED;
    }
    if (next == ReservationStatus.EXPIRED) {
      return current == ReservationStatus.HOLDING || current == ReservationStatus.PAYMENT_PENDING;
    }
    return false;
  }

  private PaymentEventOutcome resolvePaymentEventOutcome(String eventType) {
    if ("payment.succeeded.v1".equalsIgnoreCase(eventType)
        || "PAYMENT_SUCCEEDED".equals(eventType)) {
      return new PaymentEventOutcome(ReservationStatus.CONFIRMED, SeatStatus.BOOKED, null);
    }
    if ("payment.refund.completed.v1".equalsIgnoreCase(eventType)
        || "PAYMENT_CANCELLED".equals(eventType)) {
      return new PaymentEventOutcome(
          ReservationStatus.CANCELLED, SeatStatus.AVAILABLE, DEFAULT_CANCEL_REASON);
    }
    if ("payment.failed.v1".equalsIgnoreCase(eventType)
        || "PAYMENT_FAILED".equals(eventType)
        || "PAYMENT_TIMEOUT".equals(eventType)) {
      return new PaymentEventOutcome(
          ReservationStatus.FAILED, SeatStatus.AVAILABLE, DEFAULT_FAIL_REASON);
    }
    throw new ResponseStatusException(
        HttpStatus.BAD_REQUEST, "Unsupported payment event type: " + eventType);
  }

  private ReservationRecord findReservationForUpdate(Long reservationId) {
    if (reservationId == null) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Reservation id is required.");
    }
    return reservationCommandStore
        .findByIdForUpdate(reservationId)
        .orElseThrow(
            () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Reservation not found."));
  }

  private ReservationOperationResponseDto ignored(ReservationRecord reservation, String reason) {
    return new ReservationOperationResponseDto(
        reservation.reservationId(),
        reservation.seatId(),
        reservation.status().name(),
        reservation.seatStatus(),
        false,
        false,
        reason,
        now());
  }

  private ReservationDomainEventType eventTypeFor(ReservationStatus status) {
    return switch (status) {
      case CONFIRMED -> ReservationDomainEventType.RESERVATION_CONFIRMED;
      case CANCELLED -> ReservationDomainEventType.RESERVATION_CANCELLED;
      case EXPIRED -> ReservationDomainEventType.RESERVATION_EXPIRED;
      case FAILED -> ReservationDomainEventType.RESERVATION_FAILED;
      default -> throw new IllegalArgumentException("Unsupported event status: " + status);
    };
  }

  private void publishDomainEvent(
      ReservationRecord reservation,
      ReservationDomainEventType eventType,
      String reason,
      String actorType,
      String traceId,
      String sourcePaymentRequestId,
      Long sourcePaymentId) {
    OffsetDateTime occurredAt = now();
    String dedupeKey = toDedupeKey(eventType, reservation.reservationId());
    String eventId = "res_evt_" + UUID.randomUUID().toString().replace("-", "");
    ReservationDomainEventPayload payload =
        new ReservationDomainEventPayload(
            eventId,
            eventType.eventType(),
            eventType.version(),
            occurredAt,
            reservation.reservationId(),
            reservation.gameId(),
            reservation.seatId(),
            reservation.userId(),
            reservation.status().name(),
            reservation.bookingChannel(),
            reservation.bookingAudienceType(),
            reservation.deliveryMethod(),
            reason,
            actorType,
            sourcePaymentRequestId,
            sourcePaymentId,
            dedupeKey,
            traceId);
    reservationCommandStore.insertDomainEvent(
        eventId,
        eventType.eventType(),
        eventType.version(),
        reservation.reservationId(),
        dedupeKey,
        toJson(payload, reservation),
        occurredAt);
  }

  private String normalizeReason(ReservationOperationRequestDto request, String defaultReason) {
    return normalizeReason(request == null ? null : request.reason(), defaultReason);
  }

  private String toDedupeKey(ReservationDomainEventType eventType, Long reservationId) {
    String outcome =
        switch (eventType) {
          case RESERVATION_CONFIRMED -> "confirmed";
          case RESERVATION_CANCELLED -> "cancelled";
          case RESERVATION_EXPIRED -> "expired";
          case RESERVATION_FAILED -> "failed";
        };
    return "reservation:" + reservationId + ":" + outcome + ":v" + eventType.version();
  }

  private String normalizeReason(String reason, String defaultReason) {
    if (reason != null && !reason.isBlank()) {
      return reason.trim();
    }
    return defaultReason;
  }

  private String normalizeActorType(ReservationOperationRequestDto request) {
    if (request != null && request.actorType() != null && !request.actorType().isBlank()) {
      return request.actorType().trim();
    }
    return "INTERNAL";
  }

  private String toJson(ReservationDomainEventPayload payload, ReservationRecord reservation) {
    try {
      com.fasterxml.jackson.databind.node.ObjectNode tree = objectMapper.valueToTree(payload);
      if (reservation.status() == ReservationStatus.CONFIRMED) {
        com.fasterxml.jackson.databind.node.ObjectNode display =
            objectMapper.valueToTree(
                reservationCommandStore.findTicketDisplaySnapshot(reservation.seatId()));
        tree.setAll(display);
        tree.put("ticketType", reservation.ticketType());
        tree.put("priceSnapshot", reservation.priceSnapshot());
        tree.put("basePriceSnapshot", reservation.basePriceSnapshot());
        tree.put("discountAmountSnapshot", reservation.discountAmountSnapshot());
        tree.put("promotionCode", reservation.promotionCode());
        tree.put("promotionDiscountAmount", reservation.promotionDiscountAmountSnapshot());
        tree.put("paymentAmount", reservation.priceSnapshot());
      }
      return objectMapper.writeValueAsString(tree);
    } catch (JsonProcessingException exception) {
      throw new IllegalStateException(
          "Reservation domain event payload cannot be serialized.", exception);
    }
  }

  private ReservationSnapshotResponseDto toSnapshot(ReservationRecord reservation) {
    return new ReservationSnapshotResponseDto(
        reservation.reservationId(),
        reservation.userId(),
        reservation.gameId(),
        reservation.seatId(),
        reservation.status().name(),
        reservation.seatStatus(),
        reservation.holdExpiresAt(),
        reservation.confirmedAt(),
        reservation.cancelledAt(),
        reservation.failureReason(),
        reservation.bookingChannel(),
        reservation.bookingAudienceType(),
        reservation.priceSnapshot(),
        reservation.basePriceSnapshot(),
        reservation.discountAmountSnapshot(),
        reservation.pricingPolicyName(),
        reservation.promotionCode(),
        reservation.promotionDiscountAmountSnapshot(),
        reservation.ticketType(),
        reservation.deliveryMethod());
  }

  private OffsetDateTime now() {
    return OffsetDateTime.now(clock);
  }

  private void releaseHoldLockAfterCommit(ReservationRecord reservation) {
    if (holdLockService == null) {
      return;
    }
    Runnable release =
        () ->
            holdLockService.release(java.util.List.of(reservation.seatId()), reservation.userId());
    if (TransactionSynchronizationManager.isSynchronizationActive()) {
      TransactionSynchronizationManager.registerSynchronization(
          new TransactionSynchronization() {
            @Override
            public void afterCommit() {
              release.run();
            }
          });
    } else {
      release.run();
    }
  }

  private record PaymentEventOutcome(
      ReservationStatus reservationStatus, SeatStatus seatStatus, String defaultReason) {}
}

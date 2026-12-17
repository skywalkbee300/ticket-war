package com.ticketwar.ticketservice.ticket.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ticketwar.ticketservice.ticket.domain.TicketDomainEventType;
import com.ticketwar.ticketservice.ticket.domain.TicketStatus;
import com.ticketwar.ticketservice.ticket.dto.PublicTicketVerifyResponseDto;
import com.ticketwar.ticketservice.ticket.dto.TicketDomainEventPayload;
import com.ticketwar.ticketservice.ticket.dto.TicketIssueRequestDto;
import com.ticketwar.ticketservice.ticket.dto.TicketOperationRequestDto;
import com.ticketwar.ticketservice.ticket.dto.TicketOperationResponseDto;
import com.ticketwar.ticketservice.ticket.dto.TicketSnapshotResponseDto;
import com.ticketwar.ticketservice.ticket.repository.TicketCommandStore;
import com.ticketwar.ticketservice.ticket.repository.TicketIssueCandidate;
import com.ticketwar.ticketservice.ticket.repository.TicketRecord;
import com.ticketwar.ticketservice.ticket.repository.TicketUpdateCommand;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.Locale;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class TicketOperationService {

  private final TicketCommandStore ticketCommandStore;
  private final ObjectMapper objectMapper;
  private final Clock clock;
  private final TicketQrEncoder ticketQrEncoder;

  public TicketOperationService(
      TicketCommandStore ticketCommandStore,
      ObjectMapper objectMapper,
      Clock clock,
      TicketQrEncoder ticketQrEncoder) {
    this.ticketCommandStore = ticketCommandStore;
    this.objectMapper = objectMapper;
    this.clock = clock;
    this.ticketQrEncoder = ticketQrEncoder;
  }

  @Transactional(readOnly = true)
  public TicketSnapshotResponseDto getTicket(String ticketNumber) {
    return ticketCommandStore
        .findByTicketNumber(ticketNumber)
        .map(this::toSnapshot)
        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Ticket not found."));
  }

  @Transactional
  public TicketOperationResponseDto issue(TicketIssueRequestDto request, String traceId) {
    if (request == null
        || request.paymentRequestId() == null
        || request.paymentRequestId().isBlank()
        || request.reservationId() == null
        || request.paymentId() == null
        || request.userId() == null
        || request.gameId() == null
        || request.seatId() == null) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "Ticket issue snapshot is required.");
    }
    String paymentRequestId = request.paymentRequestId().trim();
    validateIssueState(request);
    ticketCommandStore.lockIssuanceKey("payment:" + paymentRequestId);
    ticketCommandStore.lockIssuanceKey("reservation:" + request.reservationId());
    if (ticketCommandStore.wasCancelled(paymentRequestId, request.reservationId())) {
      return new TicketOperationResponseDto(
          null,
          null,
          request.reservationId(),
          request.paymentId(),
          "NOT_ISSUED",
          false,
          true,
          "CANCELLED_BEFORE_ISSUANCE",
          now());
    }
    TicketIssueCandidate candidate = toIssueCandidate(request, paymentRequestId);
    TicketRecord existing =
        ticketCommandStore.findByPaymentRequestId(paymentRequestId).orElse(null);
    if (existing != null) {
      TicketRecord enriched =
          ticketCommandStore.enrichTicketProjection(paymentRequestId, candidate, now());
      return ignored(enriched, "ALREADY_ISSUED", true);
    }
    OffsetDateTime issuedAt = now();
    TicketRecord ticket =
        ticketCommandStore.insertTicket(
            candidate, generateTicketNumber(), generateQrNonce(), issuedAt);
    publishDomainEvent(
        ticket,
        TicketDomainEventType.TICKET_ISSUED,
        paymentRequestId,
        request.reason(),
        null,
        traceId);
    return response(ticket, true, false, null, issuedAt);
  }

  @Transactional
  public TicketOperationResponseDto cancel(
      String ticketNumber, TicketOperationRequestDto request, String traceId) {
    TicketRecord ticket = findTicketForUpdate(ticketNumber);
    return cancelTicket(ticket, request, traceId, ticket.paymentRequestId());
  }

  @Transactional
  public TicketOperationResponseDto cancelByPaymentRequestId(
      String paymentRequestId, TicketOperationRequestDto request, String traceId) {
    if (paymentRequestId == null || paymentRequestId.isBlank()) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Payment request id is required.");
    }
    ticketCommandStore.lockIssuanceKey("payment:" + paymentRequestId.trim());
    TicketRecord ticket =
        ticketCommandStore.findByPaymentRequestIdForUpdate(paymentRequestId.trim()).orElse(null);
    if (ticket == null) {
      ticketCommandStore.rememberCancellation("payment:" + paymentRequestId.trim(), now());
      return new TicketOperationResponseDto(
          null, null, null, null, "NOT_ISSUED", false, false, "TICKET_NOT_ISSUED", now());
    }
    return cancelTicket(ticket, request, traceId, paymentRequestId.trim());
  }

  @Transactional
  public TicketOperationResponseDto cancelByReservationId(
      Long reservationId, TicketOperationRequestDto request, String traceId) {
    if (reservationId == null) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Reservation id is required.");
    }
    ticketCommandStore.lockIssuanceKey("reservation:" + reservationId);
    TicketRecord ticket =
        ticketCommandStore.findByReservationIdForUpdate(reservationId).orElse(null);
    if (ticket == null) {
      ticketCommandStore.rememberCancellation("reservation:" + reservationId, now());
      return new TicketOperationResponseDto(
          null, null, reservationId, null, "NOT_ISSUED", false, false, "TICKET_NOT_ISSUED", now());
    }
    return cancelTicket(ticket, request, traceId, ticket.paymentRequestId());
  }

  private TicketOperationResponseDto cancelTicket(
      TicketRecord ticket,
      TicketOperationRequestDto request,
      String traceId,
      String paymentRequestId) {
    if (ticket.status() == TicketStatus.CANCELLED) {
      return ignored(ticket, "ALREADY_CANCELLED", true);
    }
    if (ticket.status() == TicketStatus.CHECKED_IN) {
      return ignored(ticket, "ALREADY_CHECKED_IN", false);
    }
    OffsetDateTime now = now();
    TicketRecord updated =
        ticketCommandStore.updateTicket(
            ticket.ticketNumber(),
            new TicketUpdateCommand(
                TicketStatus.CANCELLED,
                ticket.checkedInAt(),
                ticket.checkedInGate(),
                ticket.checkedInByAdminId(),
                now,
                now));
    publishDomainEvent(
        updated,
        TicketDomainEventType.TICKET_CANCELLED,
        paymentRequestId,
        request == null ? null : request.reason(),
        request == null ? null : request.actorId(),
        traceId);
    return response(updated, true, false, null, now);
  }

  @Transactional
  public TicketOperationResponseDto checkIn(
      String ticketNumber, TicketOperationRequestDto request, String traceId) {
    TicketRecord ticket = findTicketForUpdate(ticketNumber);
    if (ticket.status() == TicketStatus.CANCELLED) {
      return ignored(ticket, "CANCELLED_TICKET", false);
    }
    if (ticket.status() == TicketStatus.CHECKED_IN) {
      return ignored(ticket, "ALREADY_CHECKED_IN", true);
    }
    OffsetDateTime now = now();
    TicketRecord updated =
        ticketCommandStore.updateTicket(
            ticket.ticketNumber(),
            new TicketUpdateCommand(
                TicketStatus.CHECKED_IN,
                now,
                request == null ? null : normalizeText(request.gate()),
                request == null ? null : request.actorId(),
                ticket.cancelledAt(),
                now));
    publishDomainEvent(
        updated,
        TicketDomainEventType.TICKET_CHECKED_IN,
        null,
        request == null ? null : request.reason(),
        request == null ? null : request.actorId(),
        traceId);
    return response(updated, true, false, null, now);
  }

  @Transactional
  public PublicTicketVerifyResponseDto verifyAndCheckIn(
      String qrToken, Long actorId, String gate, String traceId) {
    if (actorId == null) {
      throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authentication is required.");
    }
    TicketQrEncoder.TicketQrPayload payload = ticketQrEncoder.decodeAndValidate(qrToken);
    TicketRecord ticket = findTicketForUpdate(payload.ticketNumber());
    validateQrPayload(ticket, payload);
    if (ticket.status() == TicketStatus.CANCELLED) {
      throw new ResponseStatusException(HttpStatus.CONFLICT, "Cancelled ticket cannot be used.");
    }
    if (ticket.status() == TicketStatus.CHECKED_IN) {
      throw new ResponseStatusException(HttpStatus.CONFLICT, "Ticket is already checked in.");
    }

    OffsetDateTime now = now();
    String normalizedGate = normalizeText(gate);
    TicketRecord updated =
        ticketCommandStore.updateTicket(
            ticket.ticketNumber(),
            new TicketUpdateCommand(
                TicketStatus.CHECKED_IN, now, normalizedGate, actorId, ticket.cancelledAt(), now));
    publishDomainEvent(
        updated, TicketDomainEventType.TICKET_CHECKED_IN, null, null, actorId, traceId);
    return new PublicTicketVerifyResponseDto(
        updated.ticketNumber(),
        true,
        updated.status().name(),
        updated.gameId(),
        updated.seatId(),
        updated.checkedInGate(),
        updated.checkedInAt());
  }

  private void validateQrPayload(TicketRecord ticket, TicketQrEncoder.TicketQrPayload payload) {
    boolean currentNonce =
        ticket.qrNonce() != null
            && MessageDigest.isEqual(
                ticket.qrNonce().getBytes(StandardCharsets.UTF_8),
                payload.qrNonce().getBytes(StandardCharsets.UTF_8));
    if (payload.version() != 1
        || !currentNonce
        || !"MOBILE_QR".equals(normalizeText(ticket.deliveryMethod()))) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Ticket QR token is invalid.");
    }
  }

  private TicketRecord findTicketForUpdate(String ticketNumber) {
    if (ticketNumber == null || ticketNumber.isBlank()) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Ticket number is required.");
    }
    return ticketCommandStore
        .findByTicketNumberForUpdate(ticketNumber.trim())
        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Ticket not found."));
  }

  private TicketOperationResponseDto ignored(
      TicketRecord ticket, String reason, boolean duplicate) {
    return response(ticket, false, duplicate, reason, now());
  }

  private TicketOperationResponseDto response(
      TicketRecord ticket,
      boolean applied,
      boolean duplicate,
      String ignoredReason,
      OffsetDateTime respondedAt) {
    return new TicketOperationResponseDto(
        ticket.ticketId(),
        ticket.ticketNumber(),
        ticket.reservationId(),
        ticket.paymentId(),
        ticket.status().name(),
        applied,
        duplicate,
        ignoredReason,
        respondedAt);
  }

  private void publishDomainEvent(
      TicketRecord ticket,
      TicketDomainEventType eventType,
      String paymentRequestId,
      String reason,
      Long actorId,
      String traceId) {
    OffsetDateTime occurredAt = now();
    String dedupeKey = toDedupeKey(eventType, ticket.ticketNumber());
    String eventId = "tkt_evt_" + UUID.randomUUID().toString().replace("-", "");
    TicketDomainEventPayload payload =
        new TicketDomainEventPayload(
            eventId,
            eventType.eventType(),
            eventType.version(),
            occurredAt,
            ticket.ticketId(),
            ticket.ticketNumber(),
            ticket.reservationId(),
            ticket.paymentId(),
            paymentRequestId,
            ticket.gameId(),
            ticket.seatId(),
            ticket.userId(),
            ticket.ownerUserId() == null ? ticket.userId() : ticket.ownerUserId(),
            ticket.status().name(),
            ticket.bookingChannel(),
            ticket.issuedAt(),
            ticket.cancelledAt(),
            normalizeText(reason),
            actorId,
            dedupeKey,
            traceId);
    ticketCommandStore.insertDomainEvent(
        eventId,
        eventType.eventType(),
        eventType.version(),
        ticket.ticketNumber(),
        dedupeKey,
        toJson(payload),
        occurredAt);
  }

  private TicketSnapshotResponseDto toSnapshot(TicketRecord ticket) {
    return new TicketSnapshotResponseDto(
        ticket.ticketId(),
        ticket.reservationId(),
        ticket.paymentId(),
        ticket.ticketNumber(),
        ticket.status().name(),
        ticket.userId(),
        ticket.ownerUserId(),
        ticket.gameId(),
        ticket.seatId(),
        ticket.deliveryMethod(),
        ticket.bookingChannel(),
        ticket.bookingAudienceType(),
        ticket.issuedAt(),
        ticket.checkedInAt(),
        ticket.checkedInGate(),
        ticket.checkedInByAdminId(),
        ticket.cancelledAt());
  }

  private String generateTicketNumber() {
    return "TW-" + UUID.randomUUID().toString().replace("-", "").substring(0, 20).toUpperCase();
  }

  private String generateQrNonce() {
    return UUID.randomUUID().toString().replace("-", "");
  }

  private String toDedupeKey(TicketDomainEventType eventType, String ticketNumber) {
    String outcome =
        switch (eventType) {
          case TICKET_ISSUED -> "issued";
          case TICKET_CANCELLED -> "cancelled";
          case TICKET_CHECKED_IN -> "checked-in";
        };
    return "ticket:" + ticketNumber + ":" + outcome + ":v" + eventType.version();
  }

  private String normalizeText(String value) {
    if (value == null || value.isBlank()) {
      return null;
    }
    return value.trim();
  }

  private String firstText(String value, String fallback) {
    String normalized = normalizeText(value);
    return normalized == null ? fallback : normalized;
  }

  private void validateIssueState(TicketIssueRequestDto request) {
    if (!"CONFIRMED".equals(normalizeStatus(request.reservationStatus()))) {
      throw new ResponseStatusException(HttpStatus.CONFLICT, "Confirmed reservation is required.");
    }
    if (!"SUCCESS".equals(normalizeStatus(request.paymentStatus()))) {
      throw new ResponseStatusException(HttpStatus.CONFLICT, "Successful payment is required.");
    }
  }

  private TicketIssueCandidate toIssueCandidate(
      TicketIssueRequestDto request, String paymentRequestId) {
    return new TicketIssueCandidate(
        request.reservationId(),
        request.paymentId(),
        paymentRequestId,
        request.userId(),
        request.gameId(),
        request.seatId(),
        firstText(request.deliveryMethod(), "MOBILE_QR"),
        firstText(request.bookingChannel(), "ONLINE"),
        firstText(request.bookingAudienceType(), "GENERAL"),
        request.stadiumName(),
        request.homeTeam(),
        request.awayTeam(),
        request.startsAt(),
        firstText(request.gameStatus(), "SCHEDULED"),
        request.gameStatusReason(),
        request.section(),
        request.rowLabel(),
        request.seatNumber(),
        firstText(request.ticketType(), "ADULT"),
        request.priceSnapshot(),
        request.basePriceSnapshot(),
        request.discountAmountSnapshot(),
        request.promotionCode(),
        request.promotionDiscountAmount(),
        request.paymentAmount());
  }

  private String normalizeStatus(String value) {
    return firstText(value, "").toUpperCase(Locale.ROOT);
  }

  private String toJson(TicketDomainEventPayload payload) {
    try {
      return objectMapper.writeValueAsString(payload);
    } catch (JsonProcessingException exception) {
      throw new IllegalStateException(
          "Ticket domain event payload cannot be serialized.", exception);
    }
  }

  private OffsetDateTime now() {
    return OffsetDateTime.now(clock);
  }
}

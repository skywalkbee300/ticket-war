package com.ticketwar.ticketservice.ticket.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.ticketwar.ticketservice.ticket.config.TicketQrProperties;
import com.ticketwar.ticketservice.ticket.domain.TicketStatus;
import com.ticketwar.ticketservice.ticket.dto.PublicTicketVerifyResponseDto;
import com.ticketwar.ticketservice.ticket.dto.TicketIssueRequestDto;
import com.ticketwar.ticketservice.ticket.dto.TicketOperationRequestDto;
import com.ticketwar.ticketservice.ticket.dto.TicketOperationResponseDto;
import com.ticketwar.ticketservice.ticket.repository.TicketCommandStore;
import com.ticketwar.ticketservice.ticket.repository.TicketIssueCandidate;
import com.ticketwar.ticketservice.ticket.repository.TicketRecord;
import com.ticketwar.ticketservice.ticket.repository.TicketUpdateCommand;
import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

class TicketOperationServiceTest {

  private final Clock clock = Clock.fixed(Instant.parse("2026-07-06T10:00:00Z"), ZoneOffset.UTC);
  private final InMemoryTicketCommandStore store = new InMemoryTicketCommandStore();
  private final ObjectMapper objectMapper = new ObjectMapper().registerModule(new JavaTimeModule());
  private final TicketQrEncoder ticketQrEncoder = new TicketQrEncoder(qrProperties(), objectMapper);
  private final TicketOperationService service =
      new TicketOperationService(store, objectMapper, clock, ticketQrEncoder);

  @Test
  void issue_shouldCreateTicketAndPublishEvent() {
    TicketOperationResponseDto response = service.issue(issueRequest(), "trace-1");

    assertThat(response.applied()).isTrue();
    assertThat(response.status()).isEqualTo("ISSUED");
    assertThat(response.ticketNumber()).startsWith("TW-");
    assertThat(store.ticket.status()).isEqualTo(TicketStatus.ISSUED);
    assertThat(store.events).singleElement().asString().contains("ticket.issued.v1");
    assertThat(store.payloads)
        .singleElement()
        .asString()
        .contains(
            "\"eventType\":\"ticket.issued.v1\"",
            "\"paymentRequestId\":\"pay_1\"",
            "\"ownerUserId\":30",
            "\"dedupeKey\":\"ticket:" + response.ticketNumber() + ":issued:v1\"");
  }

  @Test
  void issue_shouldReturnDuplicateWhenTicketAlreadyExists() {
    store.ticket = ticket("TW-EXISTING", TicketStatus.ISSUED);

    TicketOperationResponseDto response = service.issue(issueRequest(), "trace-1");

    assertThat(response.applied()).isFalse();
    assertThat(response.duplicate()).isTrue();
    assertThat(response.ignoredReason()).isEqualTo("ALREADY_ISSUED");
    assertThat(store.ticket.stadiumName()).isEqualTo("가상 야구장");
    assertThat(store.ticket.paymentAmount()).isEqualTo(24000);
  }

  @Test
  void issue_shouldRejectWhenSnapshotIsIncomplete() {
    assertThatThrownBy(
            () ->
                service.issue(
                    new TicketIssueRequestDto(
                        "evt-1",
                        "pay_1",
                        10L,
                        null,
                        30L,
                        40L,
                        50L,
                        "CONFIRMED",
                        "SUCCESS",
                        "MOBILE_QR",
                        "ONLINE",
                        "GENERAL",
                        null),
                    "trace-1"))
        .isInstanceOf(ResponseStatusException.class);
  }

  @Test
  void issue_shouldRejectWhenReservationOrPaymentStateIsNotReady() {
    assertThatThrownBy(
            () ->
                service.issue(
                    new TicketIssueRequestDto(
                        "evt-1",
                        "pay_1",
                        10L,
                        20L,
                        30L,
                        40L,
                        50L,
                        "HOLDING",
                        "SUCCESS",
                        "MOBILE_QR",
                        "ONLINE",
                        "GENERAL",
                        null),
                    "trace-1"))
        .isInstanceOf(ResponseStatusException.class);

    assertThatThrownBy(
            () ->
                service.issue(
                    new TicketIssueRequestDto(
                        "evt-1",
                        "pay_1",
                        10L,
                        20L,
                        30L,
                        40L,
                        50L,
                        "CONFIRMED",
                        "FAILED",
                        "MOBILE_QR",
                        "ONLINE",
                        "GENERAL",
                        null),
                    "trace-1"))
        .isInstanceOf(ResponseStatusException.class);
  }

  @Test
  void checkIn_shouldMarkTicketCheckedIn() {
    store.ticket = ticket("TW-1", TicketStatus.ISSUED);

    TicketOperationResponseDto response =
        service.checkIn(
            "TW-1", new TicketOperationRequestDto("evt-2", null, 99L, "GATE-A"), "trace-1");

    assertThat(response.applied()).isTrue();
    assertThat(response.status()).isEqualTo("CHECKED_IN");
    assertThat(store.ticket.checkedInGate()).isEqualTo("GATE-A");
  }

  @Test
  void verifyAndCheckIn_shouldValidateSignedQrAndMarkTicketCheckedIn() {
    store.ticket = ticket("TW-1", TicketStatus.ISSUED);
    String qrToken = ticketQrEncoder.encode("TW-1", "nonce");

    PublicTicketVerifyResponseDto response =
        service.verifyAndCheckIn(qrToken, 99L, " GATE-A ", "trace-1");

    assertThat(response.verified()).isTrue();
    assertThat(response.status()).isEqualTo("CHECKED_IN");
    assertThat(response.gate()).isEqualTo("GATE-A");
    assertThat(response.gameId()).isEqualTo(40L);
    assertThat(response.seatId()).isEqualTo(50L);
    assertThat(store.events).singleElement().asString().contains("ticket.checked-in.v1");
  }

  @Test
  void verifyAndCheckIn_shouldRejectRotatedQrNonce() {
    store.ticket = ticket("TW-1", TicketStatus.ISSUED);
    String staleQrToken = ticketQrEncoder.encode("TW-1", "previous-nonce");

    assertThatThrownBy(() -> service.verifyAndCheckIn(staleQrToken, 99L, "GATE-A", "trace-1"))
        .isInstanceOf(ResponseStatusException.class)
        .satisfies(
            throwable ->
                assertThat(((ResponseStatusException) throwable).getStatusCode().value())
                    .isEqualTo(400));

    assertThat(store.ticket.status()).isEqualTo(TicketStatus.ISSUED);
  }

  @Test
  void verifyAndCheckIn_shouldRejectAlreadyCheckedInTicket() {
    store.ticket = ticket("TW-1", TicketStatus.CHECKED_IN);
    String qrToken = ticketQrEncoder.encode("TW-1", "nonce");

    assertThatThrownBy(() -> service.verifyAndCheckIn(qrToken, 99L, "GATE-A", "trace-1"))
        .isInstanceOf(ResponseStatusException.class)
        .satisfies(
            throwable ->
                assertThat(((ResponseStatusException) throwable).getStatusCode().value())
                    .isEqualTo(409));

    assertThat(store.events).isEmpty();
  }

  @Test
  void cancel_shouldIgnoreCheckedInTicket() {
    store.ticket = ticket("TW-1", TicketStatus.CHECKED_IN);

    TicketOperationResponseDto response =
        service.cancel(
            "TW-1", new TicketOperationRequestDto("evt-3", "refund", 99L, null), "trace-1");

    assertThat(response.applied()).isFalse();
    assertThat(response.ignoredReason()).isEqualTo("ALREADY_CHECKED_IN");
    assertThat(store.ticket.status()).isEqualTo(TicketStatus.CHECKED_IN);
    assertThat(store.events).isEmpty();
  }

  @Test
  void cancelByPaymentRequestId_shouldCancelIssuedTicketAndPublishEvent() {
    store.ticket = ticket("TW-1", TicketStatus.ISSUED);

    TicketOperationResponseDto response =
        service.cancelByPaymentRequestId(
            "pay_1", new TicketOperationRequestDto("evt-4", "refund", 99L, null), "trace-1");

    assertThat(response.applied()).isTrue();
    assertThat(response.status()).isEqualTo("CANCELLED");
    assertThat(store.ticket.status()).isEqualTo(TicketStatus.CANCELLED);
    assertThat(store.events).singleElement().asString().contains("ticket.cancelled.v1");
    assertThat(store.payloads)
        .singleElement()
        .asString()
        .contains("\"eventType\":\"ticket.cancelled.v1\"", "\"paymentRequestId\":\"pay_1\"");
  }

  @Test
  void refundBeforeIssuanceBlocksLateConfirmedEvent() {
    service.cancelByPaymentRequestId(
        "pay_1", new TicketOperationRequestDto("refund", null, null, null), "trace");
    var response = service.issue(issueRequest(), "trace");
    assertThat(response.status()).isEqualTo("NOT_ISSUED");
    assertThat(response.ignoredReason()).isEqualTo("CANCELLED_BEFORE_ISSUANCE");
    assertThat(store.ticket).isNull();
    assertThat(store.events).isEmpty();
  }

  @Test
  void reservationCancellationBeforeIssuanceBlocksLateConfirmedEvent() {
    service.cancelByReservationId(
        10L, new TicketOperationRequestDto("cancel", null, null, null), "trace");
    assertThat(service.issue(issueRequest(), "trace").status()).isEqualTo("NOT_ISSUED");
    assertThat(store.ticket).isNull();
  }

  @Test
  void cancelByPaymentRequestId_shouldReturnNoopWhenTicketIsNotIssuedYet() {
    TicketOperationResponseDto response =
        service.cancelByPaymentRequestId(
            "pay_without_ticket",
            new TicketOperationRequestDto("evt-5", "refund", 99L, null),
            "trace-1");

    assertThat(response.applied()).isFalse();
    assertThat(response.status()).isEqualTo("NOT_ISSUED");
    assertThat(response.ignoredReason()).isEqualTo("TICKET_NOT_ISSUED");
    assertThat(store.events).isEmpty();
  }

  @Test
  void cancelByReservationId_shouldCancelIssuedTicketAndPublishEvent() {
    store.ticket = ticket("TW-1", TicketStatus.ISSUED);

    TicketOperationResponseDto response =
        service.cancelByReservationId(
            10L, new TicketOperationRequestDto("evt-6", "expired", 99L, null), "trace-1");

    assertThat(response.applied()).isTrue();
    assertThat(response.status()).isEqualTo("CANCELLED");
    assertThat(store.ticket.status()).isEqualTo(TicketStatus.CANCELLED);
    assertThat(store.events).singleElement().asString().contains("ticket.cancelled.v1");
    assertThat(store.payloads)
        .singleElement()
        .asString()
        .contains("\"eventType\":\"ticket.cancelled.v1\"", "\"paymentRequestId\":\"pay_1\"");
  }

  @Test
  void cancelByReservationId_shouldReturnNoopWhenTicketIsNotIssuedYet() {
    TicketOperationResponseDto response =
        service.cancelByReservationId(
            10L, new TicketOperationRequestDto("evt-7", "expired", 99L, null), "trace-1");

    assertThat(response.applied()).isFalse();
    assertThat(response.status()).isEqualTo("NOT_ISSUED");
    assertThat(response.reservationId()).isEqualTo(10L);
    assertThat(response.ignoredReason()).isEqualTo("TICKET_NOT_ISSUED");
    assertThat(store.events).isEmpty();
  }

  private TicketIssueRequestDto issueRequest() {
    return new TicketIssueRequestDto(
        "evt-1",
        "pay_1",
        10L,
        20L,
        30L,
        40L,
        50L,
        "CONFIRMED",
        "SUCCESS",
        "MOBILE_QR",
        "ONLINE",
        "GENERAL",
        "가상 야구장",
        "홈팀",
        "원정팀",
        OffsetDateTime.parse("2026-07-20T18:30:00+09:00"),
        "SCHEDULED",
        null,
        "1루 스카이존",
        "A",
        12,
        "ADULT",
        24000,
        24000,
        0,
        null,
        0,
        24000,
        null);
  }

  private static TicketQrProperties qrProperties() {
    TicketQrProperties properties = new TicketQrProperties();
    properties.setSecret("test-ticket-qr-secret");
    return properties;
  }

  private TicketRecord ticket(String ticketNumber, TicketStatus status) {
    return new TicketRecord(
        1L,
        10L,
        20L,
        "pay_1",
        ticketNumber,
        "nonce",
        status,
        30L,
        30L,
        40L,
        50L,
        "MOBILE_QR",
        "ONLINE",
        "GENERAL",
        OffsetDateTime.now(clock),
        null,
        null,
        null,
        null);
  }

  private class InMemoryTicketCommandStore implements TicketCommandStore {
    private final java.util.Set<String> cancellations = new java.util.HashSet<>();

    public void lockIssuanceKey(String key) {}

    public void rememberCancellation(String key, OffsetDateTime now) {
      cancellations.add(key);
    }

    public boolean wasCancelled(String paymentId, Long reservationId) {
      return cancellations.contains("payment:" + paymentId)
          || cancellations.contains("reservation:" + reservationId);
    }

    private TicketRecord ticket;
    private final List<String> events = new ArrayList<>();
    private final List<String> payloads = new ArrayList<>();

    @Override
    public Optional<TicketRecord> findByTicketNumber(String ticketNumber) {
      return Optional.ofNullable(ticket).filter(value -> value.ticketNumber().equals(ticketNumber));
    }

    @Override
    public Optional<TicketRecord> findByTicketNumberForUpdate(String ticketNumber) {
      return findByTicketNumber(ticketNumber);
    }

    @Override
    public List<TicketRecord> findByOwnerUserId(Long userId) {
      return Optional.ofNullable(ticket)
          .filter(value -> userId.equals(value.ownerUserId()))
          .stream()
          .toList();
    }

    @Override
    public List<TicketRecord> findByReservationIds(java.util.Collection<Long> reservationIds) {
      return Optional.ofNullable(ticket)
          .filter(value -> reservationIds.contains(value.reservationId()))
          .stream()
          .toList();
    }

    @Override
    public Optional<TicketRecord> findByPaymentRequestId(String paymentRequestId) {
      return Optional.ofNullable(ticket);
    }

    @Override
    public Optional<TicketRecord> findByPaymentRequestIdForUpdate(String paymentRequestId) {
      return findByPaymentRequestId(paymentRequestId);
    }

    @Override
    public Optional<TicketRecord> findByReservationIdForUpdate(Long reservationId) {
      return Optional.ofNullable(ticket)
          .filter(value -> value.reservationId().equals(reservationId));
    }

    @Override
    public TicketRecord insertTicket(
        TicketIssueCandidate candidate,
        String ticketNumber,
        String qrNonce,
        OffsetDateTime issuedAt) {
      ticket =
          new TicketRecord(
              1L,
              candidate.reservationId(),
              candidate.paymentId(),
              candidate.paymentRequestId(),
              ticketNumber,
              qrNonce,
              TicketStatus.ISSUED,
              candidate.userId(),
              candidate.userId(),
              candidate.gameId(),
              candidate.seatId(),
              candidate.deliveryMethod(),
              candidate.bookingChannel(),
              candidate.bookingAudienceType(),
              issuedAt,
              null,
              null,
              null,
              null);
      return ticket;
    }

    @Override
    public TicketRecord enrichTicketProjection(
        String paymentRequestId, TicketIssueCandidate candidate, OffsetDateTime updatedAt) {
      ticket = withProjection(ticket, candidate);
      return ticket;
    }

    @Override
    public TicketRecord transferOwnership(
        String ticketNumber, Long ownerUserId, String qrNonce, OffsetDateTime updatedAt) {
      ticket =
          new TicketRecord(
              ticket.ticketId(),
              ticket.reservationId(),
              ticket.paymentId(),
              ticket.paymentRequestId(),
              ticket.ticketNumber(),
              qrNonce,
              ticket.status(),
              ticket.userId(),
              ownerUserId,
              ticket.gameId(),
              ticket.seatId(),
              ticket.deliveryMethod(),
              ticket.bookingChannel(),
              ticket.bookingAudienceType(),
              ticket.stadiumName(),
              ticket.homeTeam(),
              ticket.awayTeam(),
              ticket.startsAt(),
              ticket.gameStatus(),
              ticket.gameStatusReason(),
              ticket.section(),
              ticket.rowLabel(),
              ticket.seatNumber(),
              ticket.ticketType(),
              ticket.priceSnapshot(),
              ticket.basePriceSnapshot(),
              ticket.discountAmountSnapshot(),
              ticket.promotionCode(),
              ticket.promotionDiscountAmount(),
              ticket.paymentAmount(),
              ticket.issuedAt(),
              ticket.checkedInAt(),
              ticket.checkedInGate(),
              ticket.checkedInByAdminId(),
              ticket.cancelledAt());
      return ticket;
    }

    @Override
    public TicketRecord updateTicket(String ticketNumber, TicketUpdateCommand command) {
      ticket =
          new TicketRecord(
              ticket.ticketId(),
              ticket.reservationId(),
              ticket.paymentId(),
              ticket.paymentRequestId(),
              ticket.ticketNumber(),
              ticket.qrNonce(),
              command.status(),
              ticket.userId(),
              ticket.ownerUserId(),
              ticket.gameId(),
              ticket.seatId(),
              ticket.deliveryMethod(),
              ticket.bookingChannel(),
              ticket.bookingAudienceType(),
              ticket.issuedAt(),
              command.checkedInAt(),
              command.checkedInGate(),
              command.checkedInByAdminId(),
              command.cancelledAt());
      return ticket;
    }

    @Override
    public void insertDomainEvent(
        String eventId,
        String eventType,
        int eventVersion,
        String ticketNumber,
        String dedupeKey,
        String payloadJson,
        OffsetDateTime createdAt) {
      events.add(eventType + ":" + dedupeKey);
      payloads.add(payloadJson);
    }

    private TicketRecord withProjection(TicketRecord current, TicketIssueCandidate candidate) {
      return new TicketRecord(
          current.ticketId(),
          current.reservationId(),
          current.paymentId(),
          current.paymentRequestId(),
          current.ticketNumber(),
          current.qrNonce(),
          current.status(),
          current.userId(),
          current.ownerUserId(),
          current.gameId(),
          current.seatId(),
          current.deliveryMethod(),
          current.bookingChannel(),
          current.bookingAudienceType(),
          candidate.stadiumName() == null ? current.stadiumName() : candidate.stadiumName(),
          candidate.homeTeam() == null ? current.homeTeam() : candidate.homeTeam(),
          candidate.awayTeam() == null ? current.awayTeam() : candidate.awayTeam(),
          candidate.startsAt() == null ? current.startsAt() : candidate.startsAt(),
          candidate.gameStatus() == null ? current.gameStatus() : candidate.gameStatus(),
          candidate.gameStatusReason() == null
              ? current.gameStatusReason()
              : candidate.gameStatusReason(),
          candidate.section() == null ? current.section() : candidate.section(),
          candidate.rowLabel() == null ? current.rowLabel() : candidate.rowLabel(),
          candidate.seatNumber() == null ? current.seatNumber() : candidate.seatNumber(),
          candidate.ticketType() == null ? current.ticketType() : candidate.ticketType(),
          candidate.priceSnapshot() == null ? current.priceSnapshot() : candidate.priceSnapshot(),
          candidate.basePriceSnapshot() == null
              ? current.basePriceSnapshot()
              : candidate.basePriceSnapshot(),
          candidate.discountAmountSnapshot() == null
              ? current.discountAmountSnapshot()
              : candidate.discountAmountSnapshot(),
          candidate.promotionCode() == null ? current.promotionCode() : candidate.promotionCode(),
          candidate.promotionDiscountAmount() == null
              ? current.promotionDiscountAmount()
              : candidate.promotionDiscountAmount(),
          candidate.paymentAmount() == null ? current.paymentAmount() : candidate.paymentAmount(),
          current.issuedAt(),
          current.checkedInAt(),
          current.checkedInGate(),
          current.checkedInByAdminId(),
          current.cancelledAt());
    }
  }
}

package com.ticketwar.ticketservice.ticket.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.ticketwar.ticketservice.ticket.domain.TicketStatus;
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
  private final TicketOperationService service =
      new TicketOperationService(
          store, new ObjectMapper().registerModule(new JavaTimeModule()), clock);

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
        null);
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
  }
}

package com.ticketwar.reservationservice.reservation.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.ticketwar.reservationservice.reservation.domain.ReservationStatus;
import com.ticketwar.reservationservice.reservation.dto.ReservationOperationRequestDto;
import com.ticketwar.reservationservice.reservation.dto.ReservationPaymentEventRequestDto;
import com.ticketwar.reservationservice.reservation.dto.ReservationPaymentEventResponseDto;
import com.ticketwar.reservationservice.reservation.dto.ReservationSnapshotUpsertRequestDto;
import com.ticketwar.reservationservice.reservation.repository.ReservationCommandStore;
import com.ticketwar.reservationservice.reservation.repository.ReservationRecord;
import com.ticketwar.reservationservice.reservation.repository.ReservationUpdateCommand;
import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

class ReservationOperationServiceTest {

  private final Clock clock = Clock.fixed(Instant.parse("2026-07-06T10:00:00Z"), ZoneOffset.UTC);
  private final InMemoryReservationCommandStore store = new InMemoryReservationCommandStore();
  private final ReservationOperationService service =
      new ReservationOperationService(
          store, new ObjectMapper().registerModule(new JavaTimeModule()), clock);

  @Test
  void confirm_shouldConfirmReservationAndBookSeat() {
    store.reservation =
        reservation(10L, ReservationStatus.PAYMENT_PENDING, "HELD", OffsetDateTime.now(clock));

    var response =
        service.confirm(
            10L, new ReservationOperationRequestDto("evt-1", null, "PAYMENT"), "trace-1");

    assertThat(response.applied()).isTrue();
    assertThat(response.status()).isEqualTo("CONFIRMED");
    assertThat(response.seatStatus()).isEqualTo("BOOKED");
    assertThat(store.reservation.confirmedAt()).isEqualTo(OffsetDateTime.now(clock));
    assertThat(store.events).singleElement().asString().contains("reservation.confirmed.v1");
    assertThat(store.payloads)
        .singleElement()
        .asString()
        .contains(
            "\"homeTeam\":\"LG\"",
            "\"awayTeam\":\"DOOSAN\"",
            "\"seatNumber\":8",
            "\"priceSnapshot\":12000");
  }

  @Test
  void syncSnapshot_shouldCreateIndependentReservationProjection() {
    ReservationSnapshotUpsertRequestDto request =
        new ReservationSnapshotUpsertRequestDto(
            10L,
            100L,
            200L,
            300L,
            "PAYMENT_PENDING",
            "HELD",
            OffsetDateTime.now(clock).plusMinutes(5),
            null,
            null,
            null,
            "ONLINE",
            "GENERAL",
            12000,
            "ADULT",
            "MOBILE_QR");

    var response = service.syncSnapshot(request);

    assertThat(response.reservationId()).isEqualTo(10L);
    assertThat(response.status()).isEqualTo("PAYMENT_PENDING");
    assertThat(response.seatStatus()).isEqualTo("HELD");
  }

  @Test
  void handlePaymentEvent_shouldIgnoreAlreadyConfirmedReservation() {
    store.reservation = reservation(10L, ReservationStatus.CONFIRMED, "BOOKED", null);

    ReservationPaymentEventResponseDto response =
        service.handlePaymentEvent(
            new ReservationPaymentEventRequestDto(
                "pay-evt-1", "payment.succeeded.v1", "pay_1", 20L, 10L, null),
            "trace-1");

    assertThat(response.applied()).isFalse();
    assertThat(response.ignoredReason()).isEqualTo("FINALIZED_CONFIRMED");
    assertThat(store.events).isEmpty();
  }

  @Test
  void handlePaymentEvent_shouldFailReservationWhenPaymentFailed() {
    store.reservation = reservation(10L, ReservationStatus.PAYMENT_PENDING, "HELD", null);

    ReservationPaymentEventResponseDto response =
        service.handlePaymentEvent(
            new ReservationPaymentEventRequestDto(
                "pay-evt-2", "payment.failed.v1", "pay_1", 20L, 10L, "declined"),
            "trace-1");

    assertThat(response.applied()).isTrue();
    assertThat(response.status()).isEqualTo("FAILED");
    assertThat(store.reservation.seatStatus()).isEqualTo("AVAILABLE");
    assertThat(store.reservation.failureReason()).isEqualTo("declined");
    assertThat(store.payloads)
        .singleElement()
        .asString()
        .contains(
            "\"eventType\":\"reservation.failed.v1\"",
            "\"sourcePaymentRequestId\":\"pay_1\"",
            "\"dedupeKey\":\"reservation:10:failed:v1\"");
  }

  @Test
  void handlePaymentEvent_shouldRejectUnsupportedEventType() {
    store.reservation = reservation(10L, ReservationStatus.PAYMENT_PENDING, "HELD", null);

    assertThatThrownBy(
            () ->
                service.handlePaymentEvent(
                    new ReservationPaymentEventRequestDto(
                        "pay-evt-3", "payment.unknown.v1", "pay_1", 20L, 10L, null),
                    "trace-1"))
        .isInstanceOf(ResponseStatusException.class);

    assertThat(store.reservation.status()).isEqualTo(ReservationStatus.PAYMENT_PENDING);
    assertThat(store.events).isEmpty();
  }

  @Test
  void releaseHoldForUser_shouldReleaseOwnedHoldAndPublishEvent() {
    store.reservation = reservation(10L, ReservationStatus.HOLDING, "HELD", null);

    var response = service.releaseHoldForUser(100L, 10L, "trace-release");

    assertThat(response.applied()).isTrue();
    assertThat(response.status()).isEqualTo("CANCELLED");
    assertThat(response.seatStatus()).isEqualTo("AVAILABLE");
    assertThat(store.events).singleElement().asString().contains("reservation.cancelled.v1");
  }

  @Test
  void releaseHoldForUser_shouldHideReservationOwnedByAnotherUser() {
    store.reservation = reservation(10L, ReservationStatus.HOLDING, "HELD", null);

    assertThatThrownBy(() -> service.releaseHoldForUser(999L, 10L, "trace-release"))
        .isInstanceOf(ResponseStatusException.class)
        .hasMessageContaining("404 NOT_FOUND");

    assertThat(store.reservation.status()).isEqualTo(ReservationStatus.HOLDING);
    assertThat(store.events).isEmpty();
  }

  @Test
  void releaseHoldForUser_shouldRejectConfirmedReservation() {
    store.reservation = reservation(10L, ReservationStatus.CONFIRMED, "BOOKED", null);

    assertThatThrownBy(() -> service.releaseHoldForUser(100L, 10L, "trace-release"))
        .isInstanceOf(ResponseStatusException.class)
        .hasMessageContaining("409 CONFLICT");

    assertThat(store.reservation.status()).isEqualTo(ReservationStatus.CONFIRMED);
    assertThat(store.events).isEmpty();
  }

  @Test
  void markPaymentPendingForUser_shouldTransitionOwnedHoldWithoutPublishingEvent() {
    store.reservation = reservation(10L, ReservationStatus.HOLDING, "HELD", null);

    var response = service.markPaymentPendingForUser(100L, 10L);

    assertThat(response.applied()).isTrue();
    assertThat(response.status()).isEqualTo("PAYMENT_PENDING");
    assertThat(response.seatStatus()).isEqualTo("HELD");
    assertThat(store.reservation.status()).isEqualTo(ReservationStatus.PAYMENT_PENDING);
    assertThat(store.events).isEmpty();
  }

  @Test
  void markPaymentPendingForUser_shouldHideReservationOwnedByAnotherUser() {
    store.reservation = reservation(10L, ReservationStatus.HOLDING, "HELD", null);

    assertThatThrownBy(() -> service.markPaymentPendingForUser(999L, 10L))
        .isInstanceOf(ResponseStatusException.class)
        .hasMessageContaining("404 NOT_FOUND");

    assertThat(store.reservation.status()).isEqualTo(ReservationStatus.HOLDING);
  }

  private ReservationRecord reservation(
      Long reservationId, ReservationStatus status, String seatStatus, OffsetDateTime confirmedAt) {
    return new ReservationRecord(
        reservationId,
        100L,
        200L,
        300L,
        status,
        seatStatus,
        OffsetDateTime.now(clock).plusMinutes(5),
        confirmedAt,
        null,
        null,
        "ONLINE",
        "GENERAL",
        12000,
        "ADULT",
        "MOBILE_QR");
  }

  private static class InMemoryReservationCommandStore implements ReservationCommandStore {

    private ReservationRecord reservation;
    private final List<String> events = new ArrayList<>();
    private final List<String> payloads = new ArrayList<>();

    @Override
    public java.util.Map<String, Object> findTicketDisplaySnapshot(Long seatId) {
      return java.util.Map.of("homeTeam", "LG", "awayTeam", "DOOSAN", "seatNumber", 8);
    }

    @Override
    public Optional<ReservationRecord> findById(Long reservationId) {
      return Optional.ofNullable(reservation);
    }

    @Override
    public Optional<ReservationRecord> findByIdForUpdate(Long reservationId) {
      return Optional.ofNullable(reservation);
    }

    @Override
    public ReservationRecord upsertSnapshot(
        ReservationSnapshotUpsertRequestDto request, OffsetDateTime syncedAt) {
      reservation =
          new ReservationRecord(
              request.reservationId(),
              request.userId(),
              request.gameId(),
              request.seatId(),
              ReservationStatus.from(request.status()),
              request.seatStatus(),
              request.holdExpiresAt(),
              request.confirmedAt(),
              request.cancelledAt(),
              request.failureReason(),
              request.bookingChannel(),
              request.bookingAudienceType(),
              request.priceSnapshot(),
              request.ticketType(),
              request.deliveryMethod());
      return reservation;
    }

    @Override
    public ReservationRecord updateReservation(
        Long reservationId, ReservationUpdateCommand command) {
      reservation =
          new ReservationRecord(
              reservation.reservationId(),
              reservation.userId(),
              reservation.gameId(),
              reservation.seatId(),
              command.status(),
              command.seatStatus(),
              command.holdExpiresAt(),
              command.confirmedAt(),
              command.cancelledAt(),
              command.failureReason(),
              reservation.bookingChannel(),
              reservation.bookingAudienceType(),
              reservation.priceSnapshot(),
              reservation.ticketType(),
              reservation.deliveryMethod());
      return reservation;
    }

    @Override
    public void insertDomainEvent(
        String eventId,
        String eventType,
        int eventVersion,
        Long reservationId,
        String dedupeKey,
        String payloadJson,
        OffsetDateTime createdAt) {
      events.add(eventType + ":" + dedupeKey);
      payloads.add(payloadJson);
    }
  }
}

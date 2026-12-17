package com.ticketwar.paymentservice.saga;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ticketwar.paymentservice.msa.kafka.KafkaDomainEventEnvelope;
import com.ticketwar.paymentservice.payment.dto.PaymentOperationResponseDto;
import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class PaymentSagaCoordinatorTest {

  private static final Clock CLOCK =
      Clock.fixed(Instant.parse("2026-07-13T00:00:00Z"), ZoneOffset.UTC);
  private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper().findAndRegisterModules();

  @Mock private PaymentSagaStore sagaStore;
  @Mock private PaymentCompensationService compensationService;

  private PaymentSagaCoordinator coordinator;

  @BeforeEach
  void setUp() {
    coordinator = new PaymentSagaCoordinator(sagaStore, compensationService, OBJECT_MAPPER, CLOCK);
  }

  @Test
  void uncorrelatedHoldReleaseIsNotASagaFailure() throws Exception {
    var event = event("reservation.cancelled.v1", "{\"reservationId\":20,\"actorType\":\"USER\"}");
    org.junit.jupiter.api.Assertions.assertNull(coordinator.process(event, "payload"));
    org.mockito.Mockito.verifyNoInteractions(compensationService);
  }

  @Test
  void numericPaymentCorrelationIsNotSilentlySkipped() throws Exception {
    var event = event("reservation.expired.v1", "{\"reservationId\":20,\"sourcePaymentId\":9}");
    org.junit.jupiter.api.Assertions.assertThrows(
        IllegalStateException.class, () -> coordinator.process(event, "payload"));
  }

  @Test
  void correlatedCancellationStillRequiresASaga() throws Exception {
    var event =
        event(
            "reservation.cancelled.v1",
            "{\"reservationId\":20,\"sourcePaymentRequestId\":\"pay-1\"}");
    org.junit.jupiter.api.Assertions.assertThrows(
        IllegalStateException.class, () -> coordinator.process(event, "payload"));
  }

  @Test
  void process_shouldAdvanceConfirmedReservationToTicketStep() throws Exception {
    PaymentSagaRecord saga = saga(PaymentSagaStatus.WAITING_RESERVATION);
    when(sagaStore.findByPaymentRequestId("pay-1")).thenReturn(Optional.of(saga));
    KafkaDomainEventEnvelope event =
        event(
            "reservation.confirmed.v1",
            "{\"sourcePaymentRequestId\":\"pay-1\",\"reservationId\":20}");

    coordinator.process(event, "payload");

    verify(sagaStore)
        .markWaitingTicket("pay-1", "event-1", "reservation.confirmed.v1", "payload", now());
  }

  @Test
  void process_shouldCompensatePaymentWhenReservationFails() throws Exception {
    PaymentSagaRecord saga = saga(PaymentSagaStatus.WAITING_RESERVATION);
    when(sagaStore.findByPaymentRequestId("pay-1")).thenReturn(Optional.of(saga));
    when(compensationService.cancel(eq("pay-1"), any(), eq("trace-1")))
        .thenReturn(
            new PaymentOperationResponseDto("pay-1", 20L, "CANCELLED", true, false, null, now()));
    KafkaDomainEventEnvelope event =
        event(
            "reservation.failed.v1",
            "{\"sourcePaymentRequestId\":\"pay-1\",\"reason\":\"seat conflict\"}");

    coordinator.process(event, "payload");

    verify(sagaStore)
        .markCompensating(
            "pay-1",
            "reservation-service",
            "seat conflict",
            "event-1",
            "reservation.failed.v1",
            "payload",
            now());
    verify(compensationService).cancel(eq("pay-1"), any(), eq("trace-1"));
    verify(sagaStore).markCompensated("pay-1", now());
  }

  @Test
  void retry_shouldReplayStoredEventAndCompleteItsLedger() throws Exception {
    String payload =
        OBJECT_MAPPER.writeValueAsString(
            event(
                "reservation.confirmed.v1",
                "{\"sourcePaymentRequestId\":\"pay-1\",\"reservationId\":20}"));
    PaymentSagaRecord saga =
        new PaymentSagaRecord(
            1L,
            "pay-1",
            20L,
            30L,
            40L,
            50L,
            null,
            PaymentSagaStatus.MANUAL_REQUIRED,
            "MANUAL_RECOVERY",
            "event-1",
            "reservation.confirmed.v1",
            payload,
            "reservation-service",
            "temporary failure",
            1,
            0,
            now(),
            now(),
            null,
            null);
    when(sagaStore.findByPaymentRequestId("pay-1")).thenReturn(Optional.of(saga));
    when(sagaStore.claimRetry(eq("event-1"), eq(now()), org.mockito.ArgumentMatchers.anyString()))
        .thenReturn(true);

    coordinator.retry("pay-1");

    verify(sagaStore)
        .markWaitingTicket("pay-1", "event-1", "reservation.confirmed.v1", payload, now());
    verify(sagaStore)
        .markEventProcessed(
            eq("event-1"), eq("pay-1"), eq(now()), org.mockito.ArgumentMatchers.anyString());
  }

  @Test
  void process_shouldKeepCurrentFailureEventForManualRetry() throws Exception {
    PaymentSagaRecord saga = saga(PaymentSagaStatus.WAITING_TICKET);
    when(sagaStore.findByPaymentRequestId("pay-1")).thenReturn(Optional.of(saga));
    KafkaDomainEventEnvelope event =
        event("ticket.issued.v1", "{\"paymentRequestId\":\"pay-1\",\"ticketNumber\":\"TW-1\"}");
    doThrow(new IllegalStateException("ticket state update failed"))
        .when(sagaStore)
        .markCompleted("pay-1", "TW-1", "event-1", "ticket.issued.v1", "payload", now());

    org.assertj.core.api.Assertions.assertThatThrownBy(() -> coordinator.process(event, "payload"))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("ticket state update failed");

    verify(sagaStore)
        .markManualRequired(
            "pay-1",
            "reservation-service",
            "ticket state update failed",
            "event-1",
            "ticket.issued.v1",
            "payload",
            now());
  }

  private KafkaDomainEventEnvelope event(String eventType, String payload) throws Exception {
    return new KafkaDomainEventEnvelope(
        "event-1",
        eventType,
        1,
        now(),
        "reservation-service",
        "RESERVATION",
        "20",
        "dedupe-1",
        "trace-1",
        OBJECT_MAPPER.readTree(payload));
  }

  private PaymentSagaRecord saga(PaymentSagaStatus status) {
    return new PaymentSagaRecord(
        1L,
        "pay-1",
        20L,
        30L,
        40L,
        50L,
        null,
        status,
        "RESERVATION_CONFIRM",
        null,
        null,
        null,
        null,
        null,
        0,
        0,
        now(),
        now(),
        null,
        null);
  }

  private OffsetDateTime now() {
    return OffsetDateTime.now(CLOCK);
  }
}

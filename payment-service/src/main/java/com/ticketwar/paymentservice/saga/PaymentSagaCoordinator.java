package com.ticketwar.paymentservice.saga;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ticketwar.paymentservice.msa.kafka.KafkaDomainEventEnvelope;
import com.ticketwar.paymentservice.payment.dto.PaymentOperationRequestDto;
import com.ticketwar.paymentservice.payment.dto.PaymentOperationResponseDto;
import java.time.Clock;
import java.time.OffsetDateTime;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PaymentSagaCoordinator {

  private final PaymentSagaStore sagaStore;
  private final PaymentCompensationService compensationService;
  private final ObjectMapper objectMapper;
  private final Clock clock;

  public PaymentSagaCoordinator(
      PaymentSagaStore sagaStore,
      PaymentCompensationService compensationService,
      ObjectMapper objectMapper,
      Clock clock) {
    this.sagaStore = sagaStore;
    this.compensationService = compensationService;
    this.objectMapper = objectMapper;
    this.clock = clock;
  }

  public String process(KafkaDomainEventEnvelope event, String payloadJson) {
    PaymentSagaRecord saga = findSaga(event);
    if (saga == null) return null;
    OffsetDateTime now = OffsetDateTime.now(clock);
    try {
      switch (event.eventType()) {
        case "reservation.confirmed.v1" ->
            sagaStore.markWaitingTicket(
                saga.paymentRequestId(), event.eventId(), event.eventType(), payloadJson, now);
        case "ticket.issued.v1" ->
            sagaStore.markCompleted(
                saga.paymentRequestId(),
                text(event.payload(), "ticketNumber"),
                event.eventId(),
                event.eventType(),
                payloadJson,
                now);
        case "reservation.failed.v1", "reservation.cancelled.v1", "reservation.expired.v1" ->
            compensate(saga, event, payloadJson, now);
        default ->
            throw new IllegalArgumentException("Unsupported Saga event: " + event.eventType());
      }
    } catch (RuntimeException exception) {
      sagaStore.markManualRequired(
          saga.paymentRequestId(),
          producer(event),
          exception.getMessage(),
          event.eventId(),
          event.eventType(),
          payloadJson,
          now);
      throw exception;
    }
    return saga.paymentRequestId();
  }

  public void retry(String paymentRequestId) {
    PaymentSagaRecord saga = requireSaga(paymentRequestId);
    if (saga.status() != PaymentSagaStatus.MANUAL_REQUIRED) {
      throw new IllegalStateException("Only manual recovery Saga can be retried.");
    }
    if (saga.lastEventId() == null || saga.lastEventPayload() == null) {
      throw new IllegalStateException("Saga recovery event is not available.");
    }
    String lease = java.util.UUID.randomUUID().toString();
    if (!sagaStore.claimRetry(saga.lastEventId(), OffsetDateTime.now(clock), lease)) {
      throw new IllegalStateException("Saga recovery event cannot be claimed.");
    }
    try {
      KafkaDomainEventEnvelope event =
          objectMapper.readValue(saga.lastEventPayload(), KafkaDomainEventEnvelope.class);
      String resolvedPaymentRequestId = process(event, saga.lastEventPayload());
      sagaStore.markEventProcessed(
          event.eventId(), resolvedPaymentRequestId, OffsetDateTime.now(clock), lease);
    } catch (Exception exception) {
      sagaStore.markEventFailed(
          saga.lastEventId(),
          paymentRequestId,
          exception.getMessage(),
          OffsetDateTime.now(clock),
          lease);
      throw new IllegalStateException("Saga event retry failed.", exception);
    }
  }

  public void compensateManually(String paymentRequestId, String reason, String traceId) {
    PaymentSagaRecord saga = requireSaga(paymentRequestId);
    if (saga.status() == PaymentSagaStatus.COMPLETED
        || saga.status() == PaymentSagaStatus.COMPENSATED) {
      throw new IllegalStateException("Completed Saga cannot be compensated.");
    }
    OffsetDateTime now = OffsetDateTime.now(clock);
    sagaStore.markCompensating(
        paymentRequestId, "OPERATOR", reason, null, "manual.compensation.v1", null, now);
    try {
      PaymentOperationResponseDto response =
          compensationService.cancel(
              paymentRequestId, new PaymentOperationRequestDto(null, reason, null), traceId);
      if ("CANCELLED".equals(response.status())) {
        sagaStore.markCompensated(paymentRequestId, now);
      }
    } catch (RuntimeException exception) {
      sagaStore.markManualRequired(
          paymentRequestId,
          "payment-service",
          exception.getMessage(),
          null,
          "manual.compensation.v1",
          null,
          now);
      throw exception;
    }
  }

  @Transactional
  public void markManualRequired(String paymentRequestId, String service, String reason) {
    sagaStore.markManualRequired(
        paymentRequestId, service, reason, null, null, null, OffsetDateTime.now(clock));
  }

  private void compensate(
      PaymentSagaRecord saga,
      KafkaDomainEventEnvelope event,
      String payloadJson,
      OffsetDateTime now) {
    String reason = firstText(text(event.payload(), "reason"), "Reservation processing failed");
    sagaStore.markCompensating(
        saga.paymentRequestId(),
        "reservation-service",
        reason,
        event.eventId(),
        event.eventType(),
        payloadJson,
        now);
    PaymentOperationResponseDto response =
        compensationService.cancel(
            saga.paymentRequestId(),
            new PaymentOperationRequestDto(event.eventId(), reason, null),
            event.traceId());
    if ("CANCELLED".equals(response.status())) {
      sagaStore.markCompensated(saga.paymentRequestId(), now);
    }
  }

  private PaymentSagaRecord findSaga(KafkaDomainEventEnvelope event) {
    String paymentRequestId =
        firstText(
            text(event.payload(), "paymentRequestId"),
            text(event.payload(), "sourcePaymentRequestId"));
    if (paymentRequestId != null) {
      return requireSaga(paymentRequestId);
    }
    Long reservationId = longValue(event.payload(), "reservationId");
    if (reservationId == null) {
      throw new IllegalArgumentException("Saga event does not identify a payment or reservation.");
    }
    var saga = sagaStore.findByReservationId(reservationId);
    if (saga.isEmpty()
        && longValue(event.payload(), "sourcePaymentId") == null
        && longValue(event.payload(), "paymentId") == null
        && ("reservation.cancelled.v1".equals(event.eventType())
            || "reservation.expired.v1".equals(event.eventType()))) {
      // Uncorrelated hold release/expiry before payment is a normal terminal event.
      return null;
    }
    return saga.orElseThrow(() -> new IllegalStateException("Payment Saga not found."));
  }

  private PaymentSagaRecord requireSaga(String paymentRequestId) {
    return sagaStore
        .findByPaymentRequestId(paymentRequestId)
        .orElseThrow(() -> new IllegalStateException("Payment Saga not found."));
  }

  private String text(JsonNode payload, String field) {
    JsonNode value = payload == null ? null : payload.get(field);
    if (value == null || value.isNull()) {
      return null;
    }
    String text = value.asText(null);
    return text == null || text.isBlank() ? null : text.trim();
  }

  private Long longValue(JsonNode payload, String field) {
    JsonNode value = payload == null ? null : payload.get(field);
    return value != null && value.canConvertToLong() ? value.asLong() : null;
  }

  private String firstText(String... values) {
    for (String value : values) {
      if (value != null && !value.isBlank()) {
        return value.trim();
      }
    }
    return null;
  }

  private String producer(KafkaDomainEventEnvelope event) {
    return firstText(event.producer(), "unknown-service");
  }
}

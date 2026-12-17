package com.ticketwar.paymentservice.saga;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ticketwar.paymentservice.msa.kafka.KafkaDomainEventEnvelope;
import java.util.Set;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Service;

@Service
public class KafkaPaymentSagaEventConsumer {

  private static final Set<String> SUPPORTED_EVENTS =
      Set.of(
          "reservation.confirmed.v1",
          "reservation.failed.v1",
          "reservation.cancelled.v1",
          "reservation.expired.v1",
          "ticket.issued.v1");

  private final ObjectMapper objectMapper;
  private final PaymentSagaStore sagaStore;
  private final PaymentSagaCoordinator coordinator;
  private final java.time.Clock clock;

  public KafkaPaymentSagaEventConsumer(
      ObjectMapper objectMapper,
      PaymentSagaStore sagaStore,
      PaymentSagaCoordinator coordinator,
      java.time.Clock clock) {
    this.objectMapper = objectMapper;
    this.sagaStore = sagaStore;
    this.coordinator = coordinator;
    this.clock = clock;
  }

  @KafkaListener(
      topics = "#{'${app.msa.saga.consumer.topics:}'.split(',')}",
      groupId = "${app.msa.saga.consumer.group-id:payment-saga-service}",
      autoStartup = "${app.msa.saga.consumer.enabled:false}")
  public boolean consume(String message) throws Exception {
    KafkaDomainEventEnvelope event =
        objectMapper.readValue(message, KafkaDomainEventEnvelope.class);
    validate(event);
    if (!SUPPORTED_EVENTS.contains(event.eventType())) {
      return false;
    }
    String lease = java.util.UUID.randomUUID().toString();
    if (!sagaStore.claimEvent(
        event.eventId(), event.eventType(), message, java.time.OffsetDateTime.now(clock), lease)) {
      if (sagaStore.isEventProcessed(event.eventId())) return false;
      throw new IllegalStateException(
          "Saga event is still being processed; retry after its lease expires.");
    }

    String paymentRequestId = null;
    try {
      paymentRequestId = coordinator.process(event, message);
      sagaStore.markEventProcessed(
          event.eventId(), paymentRequestId, java.time.OffsetDateTime.now(clock), lease);
      return true;
    } catch (RuntimeException exception) {
      sagaStore.markEventFailed(
          event.eventId(),
          paymentRequestId,
          exception.getMessage(),
          java.time.OffsetDateTime.now(clock),
          lease);
      throw exception;
    }
  }

  private void validate(KafkaDomainEventEnvelope event) {
    if (event == null || event.eventId() == null || event.eventId().isBlank()) {
      throw new IllegalArgumentException("Kafka Saga event must contain eventId.");
    }
    if (event.eventType() == null || event.eventType().isBlank()) {
      throw new IllegalArgumentException("Kafka Saga event must contain eventType.");
    }
    if (event.occurredAt() == null) {
      throw new IllegalArgumentException("Kafka Saga event must contain occurredAt.");
    }
  }
}

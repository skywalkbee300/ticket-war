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

  public KafkaPaymentSagaEventConsumer(
      ObjectMapper objectMapper, PaymentSagaStore sagaStore, PaymentSagaCoordinator coordinator) {
    this.objectMapper = objectMapper;
    this.sagaStore = sagaStore;
    this.coordinator = coordinator;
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
    if (!sagaStore.claimEvent(event.eventId(), event.eventType(), message, event.occurredAt())) {
      return false;
    }

    String paymentRequestId = null;
    try {
      paymentRequestId = coordinator.process(event, message);
      sagaStore.markEventProcessed(event.eventId(), paymentRequestId, event.occurredAt());
      return true;
    } catch (RuntimeException exception) {
      sagaStore.markEventFailed(
          event.eventId(), paymentRequestId, exception.getMessage(), event.occurredAt());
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

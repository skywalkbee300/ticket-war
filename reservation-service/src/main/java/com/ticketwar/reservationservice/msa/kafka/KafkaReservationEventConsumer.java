package com.ticketwar.reservationservice.msa.kafka;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ticketwar.reservationservice.reservation.dto.ReservationPaymentEventRequestDto;
import com.ticketwar.reservationservice.reservation.service.ReservationOperationService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Service;

@Service
public class KafkaReservationEventConsumer {

  private static final String CONSUMER_NAME = "reservation-service";
  private static final Logger log = LoggerFactory.getLogger(KafkaReservationEventConsumer.class);

  private final ObjectMapper objectMapper;
  private final KafkaConsumerInboxStore inboxStore;
  private final KafkaFailedEventStore failedEventStore;
  private final KafkaEventMetrics metrics;
  private final ReservationOperationService reservationOperationService;

  public KafkaReservationEventConsumer(
      ObjectMapper objectMapper,
      KafkaConsumerInboxStore inboxStore,
      KafkaFailedEventStore failedEventStore,
      KafkaEventMetrics metrics,
      ReservationOperationService reservationOperationService) {
    this.objectMapper = objectMapper;
    this.inboxStore = inboxStore;
    this.failedEventStore = failedEventStore;
    this.metrics = metrics;
    this.reservationOperationService = reservationOperationService;
  }

  @KafkaListener(
      topics = "#{'${app.msa.kafka.consumer.topics:}'.split(',')}",
      groupId = "${app.msa.kafka.consumer.group-id:reservation-service}",
      autoStartup = "${app.msa.kafka.consumer.enabled:false}")
  public boolean consume(String message) throws Exception {
    KafkaDomainEventEnvelope event =
        objectMapper.readValue(message, KafkaDomainEventEnvelope.class);
    validate(event);
    if (!isPaymentEvent(event.eventType())) {
      log.debug(
          "Skip Kafka reservation consumer event: eventId={}, eventType={}",
          event.eventId(),
          event.eventType());
      return false;
    }
    if (!inboxStore.start(event, CONSUMER_NAME)) {
      metrics.recordConsumerDuplicate(CONSUMER_NAME, event.eventType());
      return false;
    }

    try {
      reservationOperationService.handlePaymentEvent(toPaymentEventRequest(event), event.traceId());
      inboxStore.markProcessed(event, CONSUMER_NAME);
      metrics.recordConsumerProcessed(CONSUMER_NAME, event.eventType());
      return true;
    } catch (Exception exception) {
      inboxStore.markFailed(event, CONSUMER_NAME, exception.getMessage());
      failedEventStore.recordFailure(event, CONSUMER_NAME, message, exception.getMessage());
      metrics.recordConsumerFailed(CONSUMER_NAME, event.eventType());
      metrics.recordConsumerDlq(CONSUMER_NAME, event.eventType());
      throw exception;
    }
  }

  private ReservationPaymentEventRequestDto toPaymentEventRequest(KafkaDomainEventEnvelope event) {
    return new ReservationPaymentEventRequestDto(
        event.eventId(),
        event.eventType(),
        text(event, "paymentRequestId"),
        longValue(event, "paymentId"),
        longValue(event, "reservationId"),
        text(event, "reason"));
  }

  private boolean isPaymentEvent(String eventType) {
    return "payment.succeeded.v1".equals(eventType)
        || "payment.failed.v1".equals(eventType)
        || "payment.refund.completed.v1".equals(eventType);
  }

  private String text(KafkaDomainEventEnvelope event, String field) {
    if (event.payload() == null || event.payload().get(field) == null) {
      return null;
    }
    String value = event.payload().get(field).asText(null);
    return value == null || value.isBlank() ? null : value.trim();
  }

  private Long longValue(KafkaDomainEventEnvelope event, String field) {
    if (event.payload() == null || event.payload().get(field) == null) {
      return null;
    }
    return event.payload().get(field).canConvertToLong()
        ? event.payload().get(field).asLong()
        : null;
  }

  private void validate(KafkaDomainEventEnvelope event) {
    if (event == null || event.eventId() == null || event.eventId().isBlank()) {
      throw new IllegalArgumentException("Kafka domain event must contain eventId.");
    }
    if (event.eventType() == null || event.eventType().isBlank()) {
      throw new IllegalArgumentException("Kafka domain event must contain eventType.");
    }
  }
}

package com.ticketwar.reportingservice.msa.kafka;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Service;

@Service
public class KafkaReportingEventConsumer {

  private static final String CONSUMER_NAME = "reporting-service";
  private static final String INVALID_EVENT_TYPE = "invalid.kafka.message.v1";
  private static final Logger log = LoggerFactory.getLogger(KafkaReportingEventConsumer.class);

  private final ObjectMapper objectMapper;
  private final KafkaConsumerInboxStore inboxStore;
  private final KafkaFailedEventStore failedEventStore;
  private final KafkaEventMetrics metrics;
  private final ReportingEventProjectionStore projectionStore;

  public KafkaReportingEventConsumer(
      ObjectMapper objectMapper,
      KafkaConsumerInboxStore inboxStore,
      KafkaFailedEventStore failedEventStore,
      KafkaEventMetrics metrics,
      ReportingEventProjectionStore projectionStore) {
    this.objectMapper = objectMapper;
    this.inboxStore = inboxStore;
    this.failedEventStore = failedEventStore;
    this.metrics = metrics;
    this.projectionStore = projectionStore;
  }

  @KafkaListener(
      topics = "#{'${app.msa.kafka.consumer.topics:}'.split(',')}",
      groupId = "${app.msa.kafka.consumer.group-id:reporting-service}",
      autoStartup = "${app.msa.kafka.consumer.enabled:false}")
  public boolean consume(String message) throws Exception {
    KafkaDomainEventEnvelope event = parse(message);
    if (!inboxStore.start(event, CONSUMER_NAME)) {
      metrics.recordConsumerDuplicate(CONSUMER_NAME, event.eventType());
      boolean processed = inboxStore.isProcessed(event.eventId(), CONSUMER_NAME);
      if (processed) {
        failedEventStore.resolveByEventId(event.eventId());
      }
      return processed;
    }

    try {
      log.info(
          "Accepted Kafka reporting event: eventId={}, eventType={}, aggregateType={}, aggregateId={}",
          event.eventId(),
          event.eventType(),
          event.aggregateType(),
          event.aggregateId());
      projectionStore.project(event);
      inboxStore.markProcessed(event, CONSUMER_NAME);
      failedEventStore.resolveByEventId(event.eventId());
      metrics.recordConsumerProcessed(CONSUMER_NAME, event.eventType());
      return true;
    } catch (Exception exception) {
      inboxStore.markFailed(event, CONSUMER_NAME, exception.getMessage());
      boolean firstFailure = failedEventStore.recordFailure(event, message, exception.getMessage());
      metrics.recordConsumerFailed(CONSUMER_NAME, event.eventType());
      if (firstFailure) {
        metrics.recordConsumerFailedEvent(CONSUMER_NAME, event.eventType());
      }
      throw exception;
    }
  }

  private KafkaDomainEventEnvelope parse(String message) throws Exception {
    try {
      KafkaDomainEventEnvelope event =
          objectMapper.readValue(message, KafkaDomainEventEnvelope.class);
      validate(event);
      return event;
    } catch (Exception exception) {
      boolean firstFailure =
          failedEventStore.recordUnparseableFailure(message, exception.getMessage());
      metrics.recordConsumerFailed(CONSUMER_NAME, INVALID_EVENT_TYPE);
      if (firstFailure) {
        metrics.recordConsumerFailedEvent(CONSUMER_NAME, INVALID_EVENT_TYPE);
      }
      throw exception;
    }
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

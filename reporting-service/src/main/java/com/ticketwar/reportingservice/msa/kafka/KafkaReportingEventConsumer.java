package com.ticketwar.reportingservice.msa.kafka;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Service;

@Service
public class KafkaReportingEventConsumer {

  private static final String CONSUMER_NAME = "reporting-service";
  private static final Logger log = LoggerFactory.getLogger(KafkaReportingEventConsumer.class);

  private final ObjectMapper objectMapper;
  private final KafkaConsumerInboxStore inboxStore;

  public KafkaReportingEventConsumer(
      ObjectMapper objectMapper, KafkaConsumerInboxStore inboxStore) {
    this.objectMapper = objectMapper;
    this.inboxStore = inboxStore;
  }

  @KafkaListener(
      topics = "#{'${app.msa.kafka.consumer.topics:}'.split(',')}",
      groupId = "${app.msa.kafka.consumer.group-id:reporting-service}",
      autoStartup = "${app.msa.kafka.consumer.enabled:false}")
  public void consume(String message) throws Exception {
    KafkaDomainEventEnvelope event =
        objectMapper.readValue(message, KafkaDomainEventEnvelope.class);
    validate(event);
    if (!inboxStore.start(event, CONSUMER_NAME)) {
      return;
    }

    try {
      log.info(
          "Accepted Kafka reporting event: eventId={}, eventType={}, aggregateType={}, aggregateId={}",
          event.eventId(),
          event.eventType(),
          event.aggregateType(),
          event.aggregateId());
      inboxStore.markProcessed(event, CONSUMER_NAME);
    } catch (Exception exception) {
      inboxStore.markFailed(event, CONSUMER_NAME, exception.getMessage());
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

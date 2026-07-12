package com.ticketwar.reservationservice.msa.kafka;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.micrometer.core.instrument.Timer;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.concurrent.TimeUnit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

@Service
@ConditionalOnProperty(prefix = "app.msa.kafka.relay", name = "enabled", havingValue = "true")
public class KafkaDomainEventOutboxRelay {

  private static final Logger log = LoggerFactory.getLogger(KafkaDomainEventOutboxRelay.class);

  private final KafkaDomainEventOutboxRepository outboxRepository;
  private final KafkaEventRelayProperties properties;
  private final KafkaTemplate<String, String> kafkaTemplate;
  private final ObjectMapper objectMapper;
  private final Clock clock;
  private final TransactionTemplate transactionTemplate;
  private final KafkaEventMetrics metrics;

  public KafkaDomainEventOutboxRelay(
      KafkaDomainEventOutboxRepository outboxRepository,
      KafkaEventRelayProperties properties,
      KafkaTemplate<String, String> kafkaTemplate,
      ObjectMapper objectMapper,
      Clock clock,
      PlatformTransactionManager transactionManager,
      KafkaEventMetrics metrics) {
    this.outboxRepository = outboxRepository;
    this.properties = properties;
    this.kafkaTemplate = kafkaTemplate;
    this.objectMapper = objectMapper;
    this.clock = clock;
    this.transactionTemplate = new TransactionTemplate(transactionManager);
    this.transactionTemplate.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    this.metrics = metrics;
  }

  @Scheduled(fixedDelayString = "${app.msa.kafka.relay.poll-ms:5000}")
  public void relayDueEvents() {
    if (!properties.isEnabled()) {
      return;
    }
    for (Long outboxId :
        outboxRepository.findDueIds(
            now(), properties.getBatchSize(), properties.getProcessingTimeoutSeconds())) {
      transactionTemplate.executeWithoutResult(status -> relayOne(outboxId));
    }
  }

  private boolean relayOne(Long outboxId) {
    KafkaDomainEventOutboxRecord record =
        outboxRepository
            .findByIdForUpdate(outboxId, properties.getProcessingTimeoutSeconds())
            .orElse(null);
    if (record == null) {
      return false;
    }
    OffsetDateTime now = now();
    Timer.Sample relayTimer = metrics.startOutboxRelayTimer();
    outboxRepository.markProcessing(record.id(), now);
    try {
      JsonNode payload = objectMapper.readTree(record.payloadJson());
      KafkaDomainEventEnvelope envelope =
          new KafkaDomainEventEnvelope(
              record.eventId(),
              record.eventType(),
              record.eventVersion(),
              record.createdAt(),
              "reservation-service",
              "RESERVATION",
              record.aggregateId(),
              record.dedupeKey(),
              traceId(payload),
              payload);
      kafkaTemplate
          .send(
              properties.getTopic(), record.dedupeKey(), objectMapper.writeValueAsString(envelope))
          .get(5, TimeUnit.SECONDS);
      outboxRepository.markPublished(record.id(), now());
      log.info(
          "Published Kafka domain event: topic={}, eventId={}, eventType={}",
          properties.getTopic(),
          record.eventId(),
          record.eventType());
      metrics.recordOutboxPublished(
          properties.getTopic(), record.eventType(), record.createdAt(), relayTimer);
      return true;
    } catch (InterruptedException exception) {
      Thread.currentThread().interrupt();
      log.warn(
          "Kafka domain event relay interrupted: topic={}, eventId={}, eventType={}",
          properties.getTopic(),
          record.eventId(),
          record.eventType(),
          exception);
      outboxRepository.markFailed(
          record,
          now(),
          properties.getMaxRetryCount(),
          properties.getRetryDelaySeconds(),
          exception.getMessage());
      metrics.recordOutboxFailed(
          properties.getTopic(), record.eventType(), record.createdAt(), relayTimer);
      return false;
    } catch (Exception exception) {
      log.warn(
          "Kafka domain event relay failed: topic={}, eventId={}, eventType={}",
          properties.getTopic(),
          record.eventId(),
          record.eventType(),
          exception);
      outboxRepository.markFailed(
          record,
          now(),
          properties.getMaxRetryCount(),
          properties.getRetryDelaySeconds(),
          exception.getMessage());
      metrics.recordOutboxFailed(
          properties.getTopic(), record.eventType(), record.createdAt(), relayTimer);
      return false;
    }
  }

  private String traceId(JsonNode payload) {
    JsonNode traceId = payload == null ? null : payload.get("traceId");
    return traceId == null || traceId.isNull() ? null : traceId.asText(null);
  }

  private OffsetDateTime now() {
    return OffsetDateTime.now(clock);
  }
}

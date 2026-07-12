package com.ticketwar.notificationservice.msa.kafka;

import org.springframework.stereotype.Service;

@Service
public class KafkaFailedEventRetryService {

  private final KafkaFailedEventStore failedEventStore;
  private final KafkaNotificationEventConsumer consumer;
  private final KafkaEventMetrics metrics;

  public KafkaFailedEventRetryService(
      KafkaFailedEventStore failedEventStore,
      KafkaNotificationEventConsumer consumer,
      KafkaEventMetrics metrics) {
    this.failedEventStore = failedEventStore;
    this.consumer = consumer;
    this.metrics = metrics;
  }

  public KafkaFailedEventRetryResponse retry(KafkaFailedEventRecord record) {
    Long failedEventId = record.id();
    if (!failedEventStore.markReprocessing(failedEventId)) {
      return new KafkaFailedEventRetryResponse(
          failedEventId,
          record.eventId(),
          record.consumerName(),
          record.status().name(),
          false,
          "Event is not retryable in its current state.");
    }

    try {
      boolean processed = consumer.consume(record.rawMessage());
      if (!processed) {
        String message = "Event was not reprocessed because the inbox lease was not granted.";
        failedEventStore.markRetryFailed(failedEventId, message);
        metrics.recordConsumerRetry(record.consumerName(), record.eventType(), false);
        return new KafkaFailedEventRetryResponse(
            failedEventId, record.eventId(), record.consumerName(), "FAILED", false, message);
      }
      failedEventStore.markResolved(failedEventId);
      metrics.recordConsumerRetry(record.consumerName(), record.eventType(), true);
      return new KafkaFailedEventRetryResponse(
          failedEventId,
          record.eventId(),
          record.consumerName(),
          "RESOLVED",
          true,
          "Retry processed.");
    } catch (Exception exception) {
      failedEventStore.markRetryFailed(failedEventId, exception.getMessage());
      metrics.recordConsumerRetry(record.consumerName(), record.eventType(), false);
      return new KafkaFailedEventRetryResponse(
          failedEventId,
          record.eventId(),
          record.consumerName(),
          "FAILED",
          false,
          exception.getMessage());
    }
  }
}

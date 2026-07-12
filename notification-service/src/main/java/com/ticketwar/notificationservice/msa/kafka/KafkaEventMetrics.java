package com.ticketwar.notificationservice.msa.kafka;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.DistributionSummary;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import java.time.Clock;
import java.time.Duration;
import java.time.OffsetDateTime;
import org.springframework.stereotype.Component;

@Component
public class KafkaEventMetrics {

  private final MeterRegistry meterRegistry;
  private final Clock clock;

  public KafkaEventMetrics(MeterRegistry meterRegistry, Clock clock) {
    this.meterRegistry = meterRegistry;
    this.clock = clock;
  }

  public void recordConsumerProcessed(String consumerName, String eventType) {
    consumerCounter("ticketwar.msa.kafka.consumer.processed", consumerName, eventType).increment();
  }

  public void recordConsumerFailed(String consumerName, String eventType) {
    consumerCounter("ticketwar.msa.kafka.consumer.failed", consumerName, eventType).increment();
  }

  public void recordConsumerDuplicate(String consumerName, String eventType) {
    consumerCounter("ticketwar.msa.kafka.consumer.duplicate", consumerName, eventType).increment();
  }

  public void recordConsumerFailedEvent(String consumerName, String eventType) {
    consumerCounter("ticketwar.msa.kafka.consumer.failed_event.recorded", consumerName, eventType)
        .increment();
  }

  public void recordConsumerRetry(String consumerName, String eventType, boolean processed) {
    Counter.builder("ticketwar.msa.kafka.consumer.retry")
        .tags(
            "consumer",
            normalize(consumerName),
            "eventType",
            normalize(eventType),
            "result",
            processed ? "success" : "failed")
        .register(meterRegistry)
        .increment();
  }

  public Timer.Sample startOutboxRelayTimer() {
    return Timer.start(meterRegistry);
  }

  public void recordOutboxPublished(
      String topic, String eventType, OffsetDateTime createdAt, Timer.Sample sample) {
    outboxCounter("ticketwar.msa.kafka.outbox.published", topic, eventType).increment();
    stopRelayTimer(topic, eventType, "success", sample);
    recordOutboxLag(topic, eventType, createdAt);
  }

  public void recordOutboxFailed(
      String topic, String eventType, OffsetDateTime createdAt, Timer.Sample sample) {
    outboxCounter("ticketwar.msa.kafka.outbox.failed", topic, eventType).increment();
    stopRelayTimer(topic, eventType, "failed", sample);
    recordOutboxLag(topic, eventType, createdAt);
  }

  private Counter consumerCounter(String name, String consumerName, String eventType) {
    return Counter.builder(name)
        .tags("consumer", normalize(consumerName), "eventType", normalize(eventType))
        .register(meterRegistry);
  }

  private Counter outboxCounter(String name, String topic, String eventType) {
    return Counter.builder(name)
        .tags("topic", normalize(topic), "eventType", normalize(eventType))
        .register(meterRegistry);
  }

  private void stopRelayTimer(String topic, String eventType, String result, Timer.Sample sample) {
    if (sample == null) {
      return;
    }
    sample.stop(
        Timer.builder("ticketwar.msa.kafka.outbox.relay.duration")
            .tags("topic", normalize(topic), "eventType", normalize(eventType), "result", result)
            .register(meterRegistry));
  }

  private void recordOutboxLag(String topic, String eventType, OffsetDateTime createdAt) {
    if (createdAt == null) {
      return;
    }
    double lagSeconds =
        Math.max(0, Duration.between(createdAt, OffsetDateTime.now(clock)).toMillis() / 1000.0);
    DistributionSummary.builder("ticketwar.msa.kafka.outbox.lag.seconds")
        .tags("topic", normalize(topic), "eventType", normalize(eventType))
        .register(meterRegistry)
        .record(lagSeconds);
  }

  private String normalize(String value) {
    return value == null || value.isBlank() ? "unknown" : value.trim();
  }
}

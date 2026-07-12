package com.ticketwar.paymentservice.msa.kafka;

import static org.assertj.core.api.Assertions.assertThat;

import io.micrometer.core.instrument.Timer;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;

class KafkaEventMetricsTest {

  private static final Clock CLOCK =
      Clock.fixed(Instant.parse("2026-07-12T12:00:30Z"), ZoneOffset.UTC);

  @Test
  void recordOutboxPublished_shouldRecordCounterDurationAndLag() {
    SimpleMeterRegistry registry = new SimpleMeterRegistry();
    KafkaEventMetrics metrics = new KafkaEventMetrics(registry, CLOCK);
    Timer.Sample sample = metrics.startOutboxRelayTimer();

    metrics.recordOutboxPublished(
        "payment-events",
        "payment.succeeded.v1",
        OffsetDateTime.now(CLOCK).minusSeconds(30),
        sample);

    assertThat(
            registry
                .get("ticketwar.msa.kafka.outbox.published")
                .tags("topic", "payment-events", "eventType", "payment.succeeded.v1")
                .counter()
                .count())
        .isEqualTo(1.0);
    assertThat(
            registry
                .get("ticketwar.msa.kafka.outbox.relay.duration")
                .tags(
                    "topic",
                    "payment-events",
                    "eventType",
                    "payment.succeeded.v1",
                    "result",
                    "success")
                .timer()
                .count())
        .isEqualTo(1L);
    assertThat(
            registry
                .get("ticketwar.msa.kafka.outbox.lag.seconds")
                .tags("topic", "payment-events", "eventType", "payment.succeeded.v1")
                .summary()
                .totalAmount())
        .isEqualTo(30.0);
  }

  @Test
  void recordOutboxFailed_shouldNormalizeMissingTags() {
    SimpleMeterRegistry registry = new SimpleMeterRegistry();
    KafkaEventMetrics metrics = new KafkaEventMetrics(registry, CLOCK);

    metrics.recordOutboxFailed(null, null, null, metrics.startOutboxRelayTimer());

    assertThat(
            registry
                .get("ticketwar.msa.kafka.outbox.failed")
                .tags("topic", "unknown", "eventType", "unknown")
                .counter()
                .count())
        .isEqualTo(1.0);
  }
}

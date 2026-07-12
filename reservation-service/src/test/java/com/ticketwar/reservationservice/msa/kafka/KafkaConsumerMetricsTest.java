package com.ticketwar.reservationservice.msa.kafka;

import static org.assertj.core.api.Assertions.assertThat;

import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.time.Clock;
import org.junit.jupiter.api.Test;

class KafkaConsumerMetricsTest {

  @Test
  void consumerMetrics_shouldSeparateResultsByMetricAndRetryResult() {
    SimpleMeterRegistry registry = new SimpleMeterRegistry();
    KafkaEventMetrics metrics = new KafkaEventMetrics(registry, Clock.systemUTC());

    metrics.recordConsumerProcessed("reservation-service", "payment.succeeded.v1");
    metrics.recordConsumerFailed("reservation-service", "payment.succeeded.v1");
    metrics.recordConsumerDuplicate("reservation-service", "payment.succeeded.v1");
    metrics.recordConsumerFailedEvent("reservation-service", "payment.succeeded.v1");
    metrics.recordConsumerRetry("reservation-service", "payment.succeeded.v1", true);
    metrics.recordConsumerRetry("reservation-service", "payment.succeeded.v1", false);

    assertThat(counter(registry, "ticketwar.msa.kafka.consumer.processed", null)).isEqualTo(1.0);
    assertThat(counter(registry, "ticketwar.msa.kafka.consumer.failed", null)).isEqualTo(1.0);
    assertThat(counter(registry, "ticketwar.msa.kafka.consumer.duplicate", null)).isEqualTo(1.0);
    assertThat(counter(registry, "ticketwar.msa.kafka.consumer.failed_event.recorded", null))
        .isEqualTo(1.0);
    assertThat(counter(registry, "ticketwar.msa.kafka.consumer.retry", "success")).isEqualTo(1.0);
    assertThat(counter(registry, "ticketwar.msa.kafka.consumer.retry", "failed")).isEqualTo(1.0);
  }

  private double counter(SimpleMeterRegistry registry, String name, String result) {
    var search =
        registry
            .get(name)
            .tags("consumer", "reservation-service", "eventType", "payment.succeeded.v1");
    if (result != null) {
      search = search.tag("result", result);
    }
    return search.counter().count();
  }
}

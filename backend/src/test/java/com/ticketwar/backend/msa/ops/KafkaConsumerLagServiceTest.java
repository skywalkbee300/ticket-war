package com.ticketwar.backend.msa.ops;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import org.junit.jupiter.api.Test;

class KafkaConsumerLagServiceTest {

  @Test
  void current_shouldReturnDisabledSnapshot_withoutConnectingToBroker() {
    MsaKafkaOpsProperties properties = new MsaKafkaOpsProperties();
    properties.setEnabled(false);
    KafkaConsumerLagService service =
        new KafkaConsumerLagService(
            properties,
            Clock.fixed(Instant.parse("2026-07-13T00:00:00Z"), ZoneOffset.UTC),
            new SimpleMeterRegistry());

    KafkaConsumerLagService.LagSnapshot snapshot = service.current();

    assertFalse(snapshot.enabled());
    assertFalse(snapshot.available());
    assertTrue(snapshot.groups().isEmpty());
  }

  @Test
  void lagRecords_shouldExposePartitionAndGroupTotals() {
    KafkaConsumerLagService.PartitionLag partition =
        new KafkaConsumerLagService.PartitionLag("payment.events.v1", 0, 10, 15, 5);
    KafkaConsumerLagService.ConsumerGroupLag group =
        new KafkaConsumerLagService.ConsumerGroupLag("ticket-service", 5, List.of(partition));

    assertTrue(group.partitions().getFirst().lag() == 5);
    assertTrue(group.totalLag() == 5);
  }
}

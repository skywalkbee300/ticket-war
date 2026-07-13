package com.ticketwar.backend.msa.ops;

import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.MultiGauge;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import org.apache.kafka.clients.admin.AdminClient;
import org.apache.kafka.clients.admin.AdminClientConfig;
import org.apache.kafka.clients.admin.ListOffsetsResult.ListOffsetsResultInfo;
import org.apache.kafka.clients.admin.OffsetSpec;
import org.apache.kafka.common.TopicPartition;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

@Service
public class KafkaConsumerLagService {

  private final MsaKafkaOpsProperties properties;
  private final Clock clock;
  private final MultiGauge lagGauge;
  private volatile LagSnapshot latestSnapshot;

  public KafkaConsumerLagService(
      MsaKafkaOpsProperties properties, Clock clock, MeterRegistry meterRegistry) {
    this.properties = properties;
    this.clock = clock;
    this.lagGauge = MultiGauge.builder("ticketwar.msa.kafka.consumer.lag").register(meterRegistry);
    this.latestSnapshot = LagSnapshot.disabled(OffsetDateTime.now(clock));
  }

  @Scheduled(fixedDelayString = "${app.msa.kafka.ops.lag-scan-ms:30000}")
  public void refresh() {
    latestSnapshot = collect();
    lagGauge.register(
        latestSnapshot.groups().stream()
            .map(
                group ->
                    MultiGauge.Row.of(
                        io.micrometer.core.instrument.Tags.of("group", group.groupId()),
                        group.totalLag()))
            .toList(),
        true);
  }

  public LagSnapshot current() {
    if (properties.isEnabled() && !latestSnapshot.enabled()) {
      refresh();
    }
    return latestSnapshot;
  }

  LagSnapshot collect() {
    OffsetDateTime observedAt = OffsetDateTime.now(clock);
    if (!properties.isEnabled()) {
      return LagSnapshot.disabled(observedAt);
    }

    Map<String, Object> config = new HashMap<>();
    config.put(AdminClientConfig.BOOTSTRAP_SERVERS_CONFIG, properties.getBootstrapServers());
    config.put(
        AdminClientConfig.REQUEST_TIMEOUT_MS_CONFIG,
        (int) Math.min(Integer.MAX_VALUE, properties.getTimeout().toMillis()));

    try (AdminClient adminClient = AdminClient.create(config)) {
      List<ConsumerGroupLag> groups = new ArrayList<>();
      for (String groupId : properties.getGroupIds()) {
        if (groupId == null || groupId.isBlank()) {
          continue;
        }
        groups.add(collectGroup(adminClient, groupId.trim()));
      }
      return new LagSnapshot(true, true, groups, null, observedAt);
    } catch (Exception exception) {
      return new LagSnapshot(true, false, List.of(), safeMessage(exception), observedAt);
    }
  }

  private ConsumerGroupLag collectGroup(AdminClient adminClient, String groupId) throws Exception {
    long timeoutMillis = properties.getTimeout().toMillis();
    Map<TopicPartition, org.apache.kafka.clients.consumer.OffsetAndMetadata> committed =
        adminClient
            .listConsumerGroupOffsets(groupId)
            .partitionsToOffsetAndMetadata()
            .get(timeoutMillis, TimeUnit.MILLISECONDS);
    if (committed.isEmpty()) {
      return new ConsumerGroupLag(groupId, 0, List.of());
    }

    Map<TopicPartition, OffsetSpec> latestRequest = new HashMap<>();
    committed.keySet().forEach(partition -> latestRequest.put(partition, OffsetSpec.latest()));
    Map<TopicPartition, ListOffsetsResultInfo> latest =
        adminClient.listOffsets(latestRequest).all().get(timeoutMillis, TimeUnit.MILLISECONDS);

    List<PartitionLag> partitions =
        committed.entrySet().stream()
            .map(
                entry -> {
                  long committedOffset = entry.getValue().offset();
                  long latestOffset = latest.get(entry.getKey()).offset();
                  return new PartitionLag(
                      entry.getKey().topic(),
                      entry.getKey().partition(),
                      committedOffset,
                      latestOffset,
                      Math.max(0L, latestOffset - committedOffset));
                })
            .sorted(
                java.util.Comparator.comparing(PartitionLag::topic)
                    .thenComparingInt(PartitionLag::partition))
            .toList();
    long totalLag = partitions.stream().mapToLong(PartitionLag::lag).sum();
    return new ConsumerGroupLag(groupId, totalLag, partitions);
  }

  private String safeMessage(Exception exception) {
    Throwable cause = exception.getCause() == null ? exception : exception.getCause();
    return cause.getMessage() == null ? cause.getClass().getSimpleName() : cause.getMessage();
  }

  public record LagSnapshot(
      boolean enabled,
      boolean available,
      List<ConsumerGroupLag> groups,
      String error,
      OffsetDateTime observedAt) {
    static LagSnapshot disabled(OffsetDateTime observedAt) {
      return new LagSnapshot(false, false, List.of(), null, observedAt);
    }
  }

  public record ConsumerGroupLag(String groupId, long totalLag, List<PartitionLag> partitions) {}

  public record PartitionLag(
      String topic, int partition, long committedOffset, long latestOffset, long lag) {}
}

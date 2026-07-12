package com.ticketwar.backend.integration.reportingservice.outbox;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.List;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ReportingProjectionOutboxProcessor {

  private static final List<ReportingProjectionOutboxStatus> DUE_STATUSES =
      List.of(ReportingProjectionOutboxStatus.PENDING, ReportingProjectionOutboxStatus.FAILED);

  private final ReportingProjectionOutboxRepository repository;
  private final ReportingProjectionOutboxItemProcessor itemProcessor;
  private final ReportingProjectionOutboxProperties properties;
  private final Clock clock;

  public ReportingProjectionOutboxProcessor(
      ReportingProjectionOutboxRepository repository,
      ReportingProjectionOutboxItemProcessor itemProcessor,
      ReportingProjectionOutboxProperties properties,
      Clock clock) {
    this.repository = repository;
    this.itemProcessor = itemProcessor;
    this.properties = properties;
    this.clock = clock;
  }

  @Transactional
  public int recoverTimedOutProcessing() {
    OffsetDateTime now = now();
    return repository.recoverTimedOutProcessing(
        ReportingProjectionOutboxStatus.PROCESSING,
        ReportingProjectionOutboxStatus.FAILED,
        now.minusSeconds(properties.getProcessingTimeoutSeconds()),
        now,
        "Reporting projection processing timed out.");
  }

  public int processDue() {
    List<Long> ids =
        repository.findDueIds(
            DUE_STATUSES, now(), PageRequest.of(0, Math.max(1, properties.getBatchSize())));
    int processed = 0;
    for (Long id : ids) {
      if (itemProcessor.processOne(id)) {
        processed++;
      }
    }
    return processed;
  }

  private OffsetDateTime now() {
    return OffsetDateTime.now(clock);
  }
}

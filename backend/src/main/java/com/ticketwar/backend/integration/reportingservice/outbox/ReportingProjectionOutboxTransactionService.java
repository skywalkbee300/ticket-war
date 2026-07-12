package com.ticketwar.backend.integration.reportingservice.outbox;

import java.time.Clock;
import java.time.OffsetDateTime;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ReportingProjectionOutboxTransactionService {

  private final ReportingProjectionOutboxRepository repository;
  private final ReportingProjectionOutboxProperties properties;
  private final Clock clock;

  public ReportingProjectionOutboxTransactionService(
      ReportingProjectionOutboxRepository repository,
      ReportingProjectionOutboxProperties properties,
      Clock clock) {
    this.repository = repository;
    this.properties = properties;
    this.clock = clock;
  }

  @Transactional(propagation = Propagation.REQUIRES_NEW)
  public ReportingProjectionDelivery claim(Long outboxId) {
    if (outboxId == null) {
      return null;
    }
    OffsetDateTime now = now();
    ReportingProjectionOutbox item = repository.findByIdForUpdate(outboxId).orElse(null);
    if (item == null || !item.isProcessable(now)) {
      return null;
    }
    item.markProcessing(now);
    return new ReportingProjectionDelivery(
        item.getId(), item.getProjectionType(), item.getPayloadJson());
  }

  @Transactional(propagation = Propagation.REQUIRES_NEW)
  public void markProcessed(Long outboxId) {
    ReportingProjectionOutbox item = repository.findByIdForUpdate(outboxId).orElse(null);
    if (item != null && item.isProcessing()) {
      item.markProcessed(now());
    }
  }

  @Transactional(propagation = Propagation.REQUIRES_NEW)
  public void markFailed(Long outboxId, String failureMessage) {
    ReportingProjectionOutbox item = repository.findByIdForUpdate(outboxId).orElse(null);
    if (item != null && item.isProcessing()) {
      item.markFailed(
          failureMessage, now(), properties.getMaxRetryCount(), properties.getRetryDelaySeconds());
    }
  }

  private OffsetDateTime now() {
    return OffsetDateTime.now(clock);
  }
}

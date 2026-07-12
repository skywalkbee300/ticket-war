package com.ticketwar.backend.integration.notificationservice.outbox;

import java.time.Clock;
import java.time.OffsetDateTime;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class NotificationPreferenceProjectionOutboxTransactionService {

  private final NotificationPreferenceProjectionOutboxRepository repository;
  private final NotificationPreferenceProjectionOutboxProperties properties;
  private final Clock clock;

  public NotificationPreferenceProjectionOutboxTransactionService(
      NotificationPreferenceProjectionOutboxRepository repository,
      NotificationPreferenceProjectionOutboxProperties properties,
      Clock clock) {
    this.repository = repository;
    this.properties = properties;
    this.clock = clock;
  }

  @Transactional(propagation = Propagation.REQUIRES_NEW)
  public NotificationPreferenceProjectionDelivery claim(Long outboxId) {
    if (outboxId == null) {
      return null;
    }
    OffsetDateTime now = now();
    NotificationPreferenceProjectionOutbox item =
        repository.findByIdForUpdate(outboxId).orElse(null);
    if (item == null || !item.isProcessable(now)) {
      return null;
    }
    item.markProcessing(now);
    return new NotificationPreferenceProjectionDelivery(
        item.getId(), item.getUserId(), item.getPayloadJson());
  }

  @Transactional(propagation = Propagation.REQUIRES_NEW)
  public void markProcessed(Long outboxId) {
    NotificationPreferenceProjectionOutbox item =
        repository.findByIdForUpdate(outboxId).orElse(null);
    if (item != null && item.isProcessing()) {
      item.markProcessed(now());
    }
  }

  @Transactional(propagation = Propagation.REQUIRES_NEW)
  public void markFailed(Long outboxId, String failureMessage) {
    NotificationPreferenceProjectionOutbox item =
        repository.findByIdForUpdate(outboxId).orElse(null);
    if (item != null && item.isProcessing()) {
      item.markFailed(
          failureMessage, now(), properties.getMaxRetryCount(), properties.getRetryDelaySeconds());
    }
  }

  private OffsetDateTime now() {
    return OffsetDateTime.now(clock);
  }
}

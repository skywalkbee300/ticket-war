package com.ticketwar.backend.notification.outbox.service;

import com.ticketwar.backend.notification.config.NotificationRequestOutboxProperties;
import com.ticketwar.backend.notification.outbox.entity.NotificationRequestOutbox;
import com.ticketwar.backend.notification.outbox.entity.NotificationRequestStatus;
import com.ticketwar.backend.notification.outbox.repository.NotificationRequestOutboxRepository;
import java.time.Clock;
import java.time.OffsetDateTime;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class NotificationRequestOutboxFailureRecorder {

  private final NotificationRequestOutboxRepository outboxRepository;
  private final NotificationRequestOutboxProperties properties;
  private final Clock clock;

  public NotificationRequestOutboxFailureRecorder(
      NotificationRequestOutboxRepository outboxRepository,
      NotificationRequestOutboxProperties properties,
      Clock clock) {
    this.outboxRepository = outboxRepository;
    this.properties = properties;
    this.clock = clock;
  }

  @Transactional(propagation = Propagation.REQUIRES_NEW)
  public void recordFailure(Long outboxId, RuntimeException failure) {
    if (outboxId == null) {
      return;
    }
    NotificationRequestOutbox outbox = outboxRepository.findByIdForUpdate(outboxId).orElse(null);
    if (outbox == null
        || outbox.getStatus() == NotificationRequestStatus.PROCESSED
        || outbox.getStatus() == NotificationRequestStatus.DEAD_LETTER) {
      return;
    }
    outbox.markFailed(
        failureMessage(failure),
        OffsetDateTime.now(clock),
        properties.getMaxRetryCount(),
        properties.getRetryDelaySeconds());
  }

  private String failureMessage(RuntimeException failure) {
    if (failure == null) {
      return "Notification request processing failed.";
    }
    Throwable cause = failure;
    while (cause.getCause() != null && cause.getCause() != cause) {
      cause = cause.getCause();
    }
    return cause.getMessage() == null || cause.getMessage().isBlank()
        ? failure.getClass().getSimpleName()
        : cause.getMessage();
  }
}

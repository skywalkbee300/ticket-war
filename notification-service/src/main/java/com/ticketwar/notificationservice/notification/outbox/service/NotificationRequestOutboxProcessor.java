package com.ticketwar.notificationservice.notification.outbox.service;

import com.ticketwar.notificationservice.config.NotificationRequestOutboxProperties;
import com.ticketwar.notificationservice.notification.outbox.entity.NotificationRequestStatus;
import com.ticketwar.notificationservice.notification.outbox.repository.NotificationRequestOutboxRepository;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.List;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class NotificationRequestOutboxProcessor {

  private static final List<NotificationRequestStatus> DUE_STATUSES =
      List.of(NotificationRequestStatus.PENDING, NotificationRequestStatus.FAILED);

  private final NotificationRequestOutboxRepository outboxRepository;
  private final NotificationRequestOutboxItemProcessor itemProcessor;
  private final NotificationRequestOutboxProperties properties;
  private final Clock clock;

  public NotificationRequestOutboxProcessor(
      NotificationRequestOutboxRepository outboxRepository,
      NotificationRequestOutboxItemProcessor itemProcessor,
      NotificationRequestOutboxProperties properties,
      Clock clock) {
    this.outboxRepository = outboxRepository;
    this.itemProcessor = itemProcessor;
    this.properties = properties;
    this.clock = clock;
  }

  @Transactional(readOnly = true)
  public int processDue() {
    OffsetDateTime now = OffsetDateTime.now(clock);
    OffsetDateTime processingStaleBefore = now.minusSeconds(processingTimeoutSeconds());
    List<Long> outboxIds =
        outboxRepository.findDueIds(
            DUE_STATUSES,
            now,
            NotificationRequestStatus.PROCESSING,
            processingStaleBefore,
            PageRequest.of(0, Math.max(1, properties.getBatchSize())));
    int processedCount = 0;
    for (Long outboxId : outboxIds) {
      if (itemProcessor.processOne(outboxId)) {
        processedCount++;
      }
    }
    return processedCount;
  }

  private long processingTimeoutSeconds() {
    return Math.max(1, properties.getProcessingTimeoutSeconds());
  }
}

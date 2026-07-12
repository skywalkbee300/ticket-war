package com.ticketwar.backend.notification.outbox.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ticketwar.backend.notification.config.NotificationRequestOutboxProperties;
import com.ticketwar.backend.notification.outbox.dto.NotificationRequestPayload;
import com.ticketwar.backend.notification.outbox.entity.NotificationRequestOutbox;
import com.ticketwar.backend.notification.outbox.repository.NotificationRequestOutboxRepository;
import java.time.Clock;
import java.time.OffsetDateTime;
import org.slf4j.MDC;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

@Service
public class NotificationRequestOutboxService {

  private final NotificationRequestOutboxRepository outboxRepository;
  private final NotificationRequestOutboxItemProcessor itemProcessor;
  private final NotificationRequestOutboxProperties properties;
  private final ObjectMapper objectMapper = new ObjectMapper().findAndRegisterModules();
  private final Clock clock;

  public NotificationRequestOutboxService(
      NotificationRequestOutboxRepository outboxRepository,
      NotificationRequestOutboxItemProcessor itemProcessor,
      NotificationRequestOutboxProperties properties,
      Clock clock) {
    this.outboxRepository = outboxRepository;
    this.itemProcessor = itemProcessor;
    this.properties = properties;
    this.clock = clock;
  }

  @Transactional
  public void enqueue(String sourceType, String sourceId, NotificationRequestPayload payload) {
    if (payload == null || payload.userId() == null || payload.dedupeKey() == null) {
      return;
    }
    if (outboxRepository.existsByDedupeKey(payload.dedupeKey())) {
      return;
    }

    try {
      NotificationRequestOutbox saved =
          outboxRepository.save(
              new NotificationRequestOutbox(
                  normalizeSourceType(sourceType),
                  normalizeSourceId(sourceId),
                  payload.dedupeKey(),
                  MDC.get("traceId"),
                  toPayloadJson(payload),
                  now()));
      scheduleProcessingAfterCommit(saved.getId());
    } catch (DataIntegrityViolationException ignored) {
      // Duplicate requests are safe: dedupeKey is the user-visible notification identity.
    }
  }

  private String toPayloadJson(NotificationRequestPayload payload) {
    try {
      return objectMapper.writeValueAsString(payload);
    } catch (JsonProcessingException exception) {
      throw new IllegalArgumentException("Notification request payload cannot be serialized.");
    }
  }

  private void scheduleProcessingAfterCommit(Long outboxId) {
    if (outboxId == null || !properties.isLocalProcessingEnabled()) {
      return;
    }
    if (!TransactionSynchronizationManager.isSynchronizationActive()) {
      itemProcessor.processOne(outboxId);
      return;
    }
    TransactionSynchronizationManager.registerSynchronization(
        new TransactionSynchronization() {
          @Override
          public void afterCommit() {
            itemProcessor.processOne(outboxId);
          }
        });
  }

  private String normalizeSourceType(String sourceType) {
    if (sourceType == null || sourceType.isBlank()) {
      return "UNKNOWN";
    }
    return sourceType.trim();
  }

  private String normalizeSourceId(String sourceId) {
    if (sourceId == null || sourceId.isBlank()) {
      return "UNKNOWN";
    }
    return sourceId.trim();
  }

  private OffsetDateTime now() {
    return OffsetDateTime.now(clock);
  }
}

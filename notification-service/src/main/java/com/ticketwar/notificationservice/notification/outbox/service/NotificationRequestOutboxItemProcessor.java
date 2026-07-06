package com.ticketwar.notificationservice.notification.outbox.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ticketwar.notificationservice.config.NotificationRequestOutboxProperties;
import com.ticketwar.notificationservice.notification.outbox.dto.NotificationRequestPayload;
import com.ticketwar.notificationservice.notification.outbox.entity.NotificationRequestOutbox;
import com.ticketwar.notificationservice.notification.outbox.repository.NotificationRequestOutboxRepository;
import com.ticketwar.notificationservice.notification.service.UserNotificationService;
import java.time.Clock;
import java.time.OffsetDateTime;
import org.slf4j.MDC;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class NotificationRequestOutboxItemProcessor {

  private final NotificationRequestOutboxRepository outboxRepository;
  private final UserNotificationService userNotificationService;
  private final NotificationRequestOutboxProperties properties;
  private final ObjectMapper objectMapper;
  private final Clock clock;

  public NotificationRequestOutboxItemProcessor(
      NotificationRequestOutboxRepository outboxRepository,
      UserNotificationService userNotificationService,
      NotificationRequestOutboxProperties properties,
      ObjectMapper objectMapper,
      Clock clock) {
    this.outboxRepository = outboxRepository;
    this.userNotificationService = userNotificationService;
    this.properties = properties;
    this.objectMapper = objectMapper;
    this.clock = clock;
  }

  @Transactional(propagation = Propagation.REQUIRES_NEW)
  public boolean processOne(Long outboxId) {
    if (outboxId == null) {
      return false;
    }
    OffsetDateTime now = OffsetDateTime.now(clock);
    OffsetDateTime processingStaleBefore = now.minusSeconds(processingTimeoutSeconds());
    NotificationRequestOutbox outbox = outboxRepository.findByIdForUpdate(outboxId).orElse(null);
    if (outbox == null || !outbox.isProcessable(now, processingStaleBefore)) {
      return false;
    }

    return processWithTrace(outbox);
  }

  private long processingTimeoutSeconds() {
    return Math.max(1, properties.getProcessingTimeoutSeconds());
  }

  private boolean processWithTrace(NotificationRequestOutbox outbox) {
    String previousTraceId = MDC.get("traceId");
    if (outbox.getTraceId() != null && !outbox.getTraceId().isBlank()) {
      MDC.put("traceId", outbox.getTraceId());
    }
    try {
      outbox.markProcessing(OffsetDateTime.now(clock));
      NotificationRequestPayload payload =
          objectMapper.readValue(outbox.getPayloadJson(), NotificationRequestPayload.class);
      userNotificationService.createRequestedNotification(payload);
      outbox.markProcessed(OffsetDateTime.now(clock));
      return true;
    } catch (Exception exception) {
      outbox.markFailed(
          exception.getMessage(),
          OffsetDateTime.now(clock),
          properties.getMaxRetryCount(),
          properties.getRetryDelaySeconds());
      return false;
    } finally {
      if (previousTraceId == null) {
        MDC.remove("traceId");
      } else {
        MDC.put("traceId", previousTraceId);
      }
    }
  }
}

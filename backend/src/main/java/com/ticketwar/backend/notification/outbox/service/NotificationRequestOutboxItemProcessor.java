package com.ticketwar.backend.notification.outbox.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ticketwar.backend.notification.config.NotificationRequestOutboxProperties;
import com.ticketwar.backend.notification.outbox.dto.NotificationRequestPayload;
import com.ticketwar.backend.notification.outbox.entity.NotificationRequestOutbox;
import com.ticketwar.backend.notification.outbox.repository.NotificationRequestOutboxRepository;
import com.ticketwar.backend.notification.service.UserNotificationService;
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
  private final ObjectMapper objectMapper = new ObjectMapper().findAndRegisterModules();
  private final Clock clock;

  public NotificationRequestOutboxItemProcessor(
      NotificationRequestOutboxRepository outboxRepository,
      UserNotificationService userNotificationService,
      NotificationRequestOutboxProperties properties,
      Clock clock) {
    this.outboxRepository = outboxRepository;
    this.userNotificationService = userNotificationService;
    this.properties = properties;
    this.clock = clock;
  }

  @Transactional(propagation = Propagation.REQUIRES_NEW)
  public boolean processOne(Long outboxId) {
    if (outboxId == null) {
      return false;
    }
    OffsetDateTime now = now();
    NotificationRequestOutbox outbox = outboxRepository.findByIdForUpdate(outboxId).orElse(null);
    if (outbox == null || !outbox.isProcessable(now)) {
      return false;
    }

    return processWithTrace(outbox);
  }

  private boolean processWithTrace(NotificationRequestOutbox outbox) {
    String previousTraceId = MDC.get("traceId");
    if (outbox.getTraceId() != null && !outbox.getTraceId().isBlank()) {
      MDC.put("traceId", outbox.getTraceId());
    }
    try {
      outbox.markProcessing(now());
      NotificationRequestPayload payload =
          objectMapper.readValue(outbox.getPayloadJson(), NotificationRequestPayload.class);
      userNotificationService.createRequestedNotification(payload);
      outbox.markProcessed(now());
      return true;
    } catch (Exception exception) {
      outbox.markFailed(
          exception.getMessage(),
          now(),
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

  private OffsetDateTime now() {
    return OffsetDateTime.now(clock);
  }
}

package com.ticketwar.backend.integration.notificationservice.outbox;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ticketwar.backend.integration.notificationservice.ExternalNotificationPreferenceSyncRequest;
import com.ticketwar.backend.integration.notificationservice.ExternalNotificationServiceClient;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.List;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class NotificationPreferenceProjectionOutboxProcessor {

  private static final List<NotificationPreferenceProjectionOutboxStatus> DUE_STATUSES =
      List.of(
          NotificationPreferenceProjectionOutboxStatus.PENDING,
          NotificationPreferenceProjectionOutboxStatus.FAILED);

  private final NotificationPreferenceProjectionOutboxRepository repository;
  private final NotificationPreferenceProjectionOutboxTransactionService transactionService;
  private final NotificationPreferenceProjectionOutboxProperties properties;
  private final ExternalNotificationServiceClient client;
  private final ObjectMapper objectMapper = new ObjectMapper().findAndRegisterModules();
  private final Clock clock;

  public NotificationPreferenceProjectionOutboxProcessor(
      NotificationPreferenceProjectionOutboxRepository repository,
      NotificationPreferenceProjectionOutboxTransactionService transactionService,
      NotificationPreferenceProjectionOutboxProperties properties,
      ExternalNotificationServiceClient client,
      Clock clock) {
    this.repository = repository;
    this.transactionService = transactionService;
    this.properties = properties;
    this.client = client;
    this.clock = clock;
  }

  @Transactional
  public int recoverTimedOutProcessing() {
    OffsetDateTime now = now();
    return repository.recoverTimedOutProcessing(
        NotificationPreferenceProjectionOutboxStatus.PROCESSING,
        NotificationPreferenceProjectionOutboxStatus.FAILED,
        now.minusSeconds(properties.getProcessingTimeoutSeconds()),
        now,
        "Notification preference projection processing timed out.");
  }

  public int processDue() {
    List<Long> ids =
        repository.findDueIds(DUE_STATUSES, now(), PageRequest.of(0, properties.getBatchSize()));
    int processed = 0;
    for (Long id : ids) {
      if (processOne(id)) {
        processed++;
      }
    }
    return processed;
  }

  public boolean processOne(Long outboxId) {
    NotificationPreferenceProjectionDelivery delivery = transactionService.claim(outboxId);
    if (delivery == null) {
      return false;
    }
    try {
      ExternalNotificationPreferenceSyncRequest request =
          objectMapper.readValue(
              delivery.payloadJson(), ExternalNotificationPreferenceSyncRequest.class);
      client.syncPreference(delivery.userId(), request);
      transactionService.markProcessed(delivery.outboxId());
      return true;
    } catch (Exception exception) {
      transactionService.markFailed(delivery.outboxId(), exception.getMessage());
      return false;
    }
  }

  private OffsetDateTime now() {
    return OffsetDateTime.now(clock);
  }
}

package com.ticketwar.backend.integration.notificationservice;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ticketwar.backend.integration.notificationservice.outbox.NotificationPreferenceProjectionOutbox;
import com.ticketwar.backend.integration.notificationservice.outbox.NotificationPreferenceProjectionOutboxRepository;
import com.ticketwar.backend.notification.preference.entity.NotificationPreference;
import java.time.Clock;
import java.time.OffsetDateTime;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class NotificationPreferenceProjectionSyncService {

  private final ExternalNotificationServiceProperties properties;
  private final NotificationPreferenceProjectionOutboxRepository outboxRepository;
  private final ObjectMapper objectMapper = new ObjectMapper().findAndRegisterModules();
  private final Clock clock;

  public NotificationPreferenceProjectionSyncService(
      ExternalNotificationServiceProperties properties,
      NotificationPreferenceProjectionOutboxRepository outboxRepository,
      Clock clock) {
    this.properties = properties;
    this.outboxRepository = outboxRepository;
    this.clock = clock;
  }

  @Transactional
  public void sync(NotificationPreference preference) {
    if (!properties.isPreferenceSyncEnabled()) {
      return;
    }
    ExternalNotificationPreferenceSyncRequest request =
        new ExternalNotificationPreferenceSyncRequest(
            preference.isEmailEnabled(),
            preference.isSmsEnabled(),
            preference.getPhoneNumber(),
            preference.isPaymentNotificationsEnabled(),
            preference.isRefundNotificationsEnabled(),
            preference.isResaleOfferNotificationsEnabled(),
            preference.isGameChangeNotificationsEnabled(),
            preference.isInquiryNotificationsEnabled(),
            preference.getUpdatedAt());
    outboxRepository.save(
        new NotificationPreferenceProjectionOutbox(
            preference.getUserId(), toJson(request), OffsetDateTime.now(clock)));
  }

  private String toJson(ExternalNotificationPreferenceSyncRequest request) {
    try {
      return objectMapper.writeValueAsString(request);
    } catch (JsonProcessingException exception) {
      throw new IllegalArgumentException(
          "Notification preference projection payload cannot be serialized.", exception);
    }
  }
}

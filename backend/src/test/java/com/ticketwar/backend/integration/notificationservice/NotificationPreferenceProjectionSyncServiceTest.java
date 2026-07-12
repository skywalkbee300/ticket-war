package com.ticketwar.backend.integration.notificationservice;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ticketwar.backend.integration.notificationservice.outbox.NotificationPreferenceProjectionOutbox;
import com.ticketwar.backend.integration.notificationservice.outbox.NotificationPreferenceProjectionOutboxRepository;
import com.ticketwar.backend.notification.preference.entity.NotificationPreference;
import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class NotificationPreferenceProjectionSyncServiceTest {

  @Mock private ExternalNotificationServiceProperties properties;
  @Mock private NotificationPreferenceProjectionOutboxRepository outboxRepository;

  private NotificationPreferenceProjectionSyncService service;

  @BeforeEach
  void setUp() {
    service =
        new NotificationPreferenceProjectionSyncService(
            properties,
            outboxRepository,
            Clock.fixed(Instant.parse("2026-07-12T00:02:00Z"), ZoneOffset.UTC));
  }

  @Test
  void sync_shouldSkipWhenProjectionSyncIsDisabled() {
    service.sync(preference());

    verify(outboxRepository, never())
        .save(org.mockito.ArgumentMatchers.any(NotificationPreferenceProjectionOutbox.class));
  }

  @Test
  void sync_shouldPersistCurrentPreferenceSnapshotInOutbox() {
    when(properties.isPreferenceSyncEnabled()).thenReturn(true);

    service.sync(preference());

    ArgumentCaptor<NotificationPreferenceProjectionOutbox> captor =
        ArgumentCaptor.forClass(NotificationPreferenceProjectionOutbox.class);
    verify(outboxRepository).save(captor.capture());
    assertEquals(10L, captor.getValue().getUserId());
    org.junit.jupiter.api.Assertions.assertTrue(
        captor.getValue().getPayloadJson().contains("010-1234-5678"));
  }

  private NotificationPreference preference() {
    NotificationPreference preference =
        new NotificationPreference(10L, OffsetDateTime.parse("2026-07-12T00:00:00Z"));
    preference.update(
        false,
        true,
        "010-1234-5678",
        true,
        false,
        true,
        true,
        true,
        OffsetDateTime.parse("2026-07-12T00:01:00Z"));
    return preference;
  }
}

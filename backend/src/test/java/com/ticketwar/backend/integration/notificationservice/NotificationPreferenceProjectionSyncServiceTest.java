package com.ticketwar.backend.integration.notificationservice;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ticketwar.backend.global.exception.BusinessException;
import com.ticketwar.backend.notification.preference.entity.NotificationPreference;
import java.time.OffsetDateTime;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.client.RestClientException;

@ExtendWith(MockitoExtension.class)
class NotificationPreferenceProjectionSyncServiceTest {

  @Mock private ExternalNotificationServiceProperties properties;
  @Mock private ExternalNotificationServiceClient client;

  private NotificationPreferenceProjectionSyncService service;

  @BeforeEach
  void setUp() {
    service = new NotificationPreferenceProjectionSyncService(properties, client);
  }

  @Test
  void sync_shouldSkipWhenProjectionSyncIsDisabled() {
    NotificationPreference preference = preference();

    service.sync(preference);

    verify(client, never())
        .syncPreference(org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.any());
  }

  @Test
  void sync_shouldSendCurrentPreferenceSnapshot() {
    NotificationPreference preference = preference();
    when(properties.isPreferenceSyncEnabled()).thenReturn(true);

    service.sync(preference);

    verify(client)
        .syncPreference(org.mockito.ArgumentMatchers.eq(10L), org.mockito.ArgumentMatchers.any());
  }

  @Test
  void sync_shouldFailOriginalUpdateWhenNotificationServiceIsUnavailable() {
    NotificationPreference preference = preference();
    when(properties.isPreferenceSyncEnabled()).thenReturn(true);
    org.mockito.Mockito.doThrow(new RestClientException("down"))
        .when(client)
        .syncPreference(org.mockito.ArgumentMatchers.eq(10L), org.mockito.ArgumentMatchers.any());

    assertThrows(BusinessException.class, () -> service.sync(preference));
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

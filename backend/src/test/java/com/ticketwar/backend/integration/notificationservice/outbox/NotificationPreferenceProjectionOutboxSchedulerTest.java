package com.ticketwar.backend.integration.notificationservice.outbox;

import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ticketwar.backend.integration.notificationservice.ExternalNotificationServiceProperties;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class NotificationPreferenceProjectionOutboxSchedulerTest {

  @Mock private ExternalNotificationServiceProperties properties;
  @Mock private NotificationPreferenceProjectionOutboxProcessor processor;

  @Test
  void process_shouldRecoverAndDeliverWhenSyncIsEnabled() {
    when(properties.isPreferenceSyncEnabled()).thenReturn(true);
    NotificationPreferenceProjectionOutboxScheduler scheduler =
        new NotificationPreferenceProjectionOutboxScheduler(properties, processor);

    scheduler.process();

    verify(processor).recoverTimedOutProcessing();
    verify(processor).processDue();
  }

  @Test
  void process_shouldSkipWhenSyncIsDisabled() {
    NotificationPreferenceProjectionOutboxScheduler scheduler =
        new NotificationPreferenceProjectionOutboxScheduler(properties, processor);

    scheduler.process();

    verify(processor, never()).processDue();
  }
}

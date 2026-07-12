package com.ticketwar.notificationservice.notification.preference.service;

import static org.mockito.Mockito.verify;

import com.ticketwar.notificationservice.notification.preference.dto.NotificationPreferenceProjectionRequest;
import com.ticketwar.notificationservice.notification.preference.repository.NotificationPreferenceRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class NotificationPreferenceServiceTest {

  @Mock private NotificationPreferenceRepository notificationPreferenceRepository;

  @Test
  void sync_shouldUpsertVersionedPreferenceProjection() {
    NotificationPreferenceService service =
        new NotificationPreferenceService(
            notificationPreferenceRepository,
            Clock.fixed(Instant.parse("2026-07-12T00:00:00Z"), ZoneOffset.UTC));
    OffsetDateTime updatedAt = OffsetDateTime.parse("2026-07-12T00:01:00Z");
    NotificationPreferenceProjectionRequest request =
        new NotificationPreferenceProjectionRequest(
            false, true, " 010-1234-5678 ", true, false, true, true, true, updatedAt);

    service.sync(10L, request);

    verify(notificationPreferenceRepository)
        .upsertIfNewer(10L, false, true, "010-1234-5678", true, false, true, true, true, updatedAt);
  }
}

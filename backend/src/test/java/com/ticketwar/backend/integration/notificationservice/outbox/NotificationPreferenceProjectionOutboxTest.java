package com.ticketwar.backend.integration.notificationservice.outbox;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.OffsetDateTime;
import org.junit.jupiter.api.Test;

class NotificationPreferenceProjectionOutboxTest {

  @Test
  void lifecycle_shouldMoveFromPendingToProcessed() {
    OffsetDateTime now = OffsetDateTime.parse("2026-07-12T00:00:00Z");
    NotificationPreferenceProjectionOutbox outbox =
        new NotificationPreferenceProjectionOutbox(10L, "{}", now);

    assertTrue(outbox.isProcessable(now));
    outbox.markProcessing(now.plusSeconds(1));
    assertTrue(outbox.isProcessing());
    outbox.markProcessed(now.plusSeconds(2));

    assertEquals(NotificationPreferenceProjectionOutboxStatus.PROCESSED, outbox.getStatus());
    assertNull(outbox.getLastError());
  }

  @Test
  void markFailed_shouldMoveToDeadLetterAtRetryLimit() {
    OffsetDateTime now = OffsetDateTime.parse("2026-07-12T00:00:00Z");
    NotificationPreferenceProjectionOutbox outbox =
        new NotificationPreferenceProjectionOutbox(10L, "{}", now);
    outbox.markProcessing(now);

    outbox.markFailed("down", now.plusSeconds(1), 1, 30);

    assertEquals(NotificationPreferenceProjectionOutboxStatus.DEAD_LETTER, outbox.getStatus());
    assertEquals(1, outbox.getAttemptCount());
    assertEquals("down", outbox.getLastError());
  }
}

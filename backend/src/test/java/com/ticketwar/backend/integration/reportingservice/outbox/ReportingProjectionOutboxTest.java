package com.ticketwar.backend.integration.reportingservice.outbox;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.OffsetDateTime;
import org.junit.jupiter.api.Test;

class ReportingProjectionOutboxTest {

  private static final OffsetDateTime NOW = OffsetDateTime.parse("2026-07-12T00:00:00Z");

  @Test
  void lifecycle_shouldRetryThenMoveToDeadLetterAtConfiguredLimit() {
    ReportingProjectionOutbox item =
        new ReportingProjectionOutbox(ReportingProjectionType.GAME, "game:10", "{}", NOW);

    assertTrue(item.isProcessable(NOW));
    item.markProcessing(NOW);
    assertFalse(item.isProcessable(NOW));

    item.markFailed("temporary failure", NOW, 2, 30);
    assertEquals(ReportingProjectionOutboxStatus.FAILED, item.getStatus());
    assertEquals(NOW.plusSeconds(30), item.getNextRetryAt());
    assertFalse(item.isProcessable(NOW.plusSeconds(29)));
    assertTrue(item.isProcessable(NOW.plusSeconds(30)));

    item.markFailed("x".repeat(600), NOW.plusSeconds(30), 2, 30);
    assertEquals(ReportingProjectionOutboxStatus.DEAD_LETTER, item.getStatus());
    assertEquals(2, item.getAttemptCount());
    assertEquals(500, item.getLastError().length());
    assertNull(item.getNextRetryAt());
  }

  @Test
  void markFailed_shouldUseSafeDefaultsForBlankMessageAndInvalidRetrySettings() {
    ReportingProjectionOutbox item =
        new ReportingProjectionOutbox(ReportingProjectionType.OPERATIONAL, "ops", "{}", NOW);

    item.markFailed(" ", NOW, 0, 0);

    assertEquals(ReportingProjectionOutboxStatus.DEAD_LETTER, item.getStatus());
    assertEquals("Reporting projection delivery failed.", item.getLastError());
  }
}

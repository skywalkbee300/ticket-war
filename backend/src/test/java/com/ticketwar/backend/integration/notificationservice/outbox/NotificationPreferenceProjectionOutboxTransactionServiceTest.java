package com.ticketwar.backend.integration.notificationservice.outbox;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class NotificationPreferenceProjectionOutboxTransactionServiceTest {

  @Mock private NotificationPreferenceProjectionOutboxRepository repository;

  private NotificationPreferenceProjectionOutboxTransactionService service;

  @BeforeEach
  void setUp() {
    service =
        new NotificationPreferenceProjectionOutboxTransactionService(
            repository,
            new NotificationPreferenceProjectionOutboxProperties(),
            Clock.fixed(Instant.parse("2026-07-12T00:00:00Z"), ZoneOffset.UTC));
  }

  @Test
  void claim_shouldPersistProcessingBeforeReturningDelivery() {
    NotificationPreferenceProjectionOutbox outbox = outbox();
    when(repository.findByIdForUpdate(1L)).thenReturn(Optional.of(outbox));

    NotificationPreferenceProjectionDelivery delivery = service.claim(1L);

    assertEquals(1L, delivery.outboxId());
    assertEquals(10L, delivery.userId());
    assertEquals(NotificationPreferenceProjectionOutboxStatus.PROCESSING, outbox.getStatus());
  }

  @Test
  void claim_shouldReturnNullForMissingItem() {
    assertNull(service.claim(null));
  }

  @Test
  void completionMethods_shouldFinalizeOnlyClaimedItem() {
    NotificationPreferenceProjectionOutbox processed = outbox();
    processed.markProcessing(OffsetDateTime.parse("2026-07-12T00:00:00Z"));
    when(repository.findByIdForUpdate(1L)).thenReturn(Optional.of(processed));
    service.markProcessed(1L);
    assertEquals(NotificationPreferenceProjectionOutboxStatus.PROCESSED, processed.getStatus());

    NotificationPreferenceProjectionOutbox failed = outbox();
    failed.markProcessing(OffsetDateTime.parse("2026-07-12T00:00:00Z"));
    when(repository.findByIdForUpdate(2L)).thenReturn(Optional.of(failed));
    service.markFailed(2L, "down");
    assertEquals(NotificationPreferenceProjectionOutboxStatus.FAILED, failed.getStatus());
    assertEquals(1, failed.getAttemptCount());
  }

  private NotificationPreferenceProjectionOutbox outbox() {
    NotificationPreferenceProjectionOutbox outbox =
        new NotificationPreferenceProjectionOutbox(
            10L, "{}", OffsetDateTime.parse("2026-07-12T00:00:00Z"));
    ReflectionTestUtils.setField(outbox, "id", 1L);
    return outbox;
  }
}

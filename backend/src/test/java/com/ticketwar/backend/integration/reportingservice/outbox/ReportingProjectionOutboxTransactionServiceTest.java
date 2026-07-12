package com.ticketwar.backend.integration.reportingservice.outbox;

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
class ReportingProjectionOutboxTransactionServiceTest {

  @Mock private ReportingProjectionOutboxRepository repository;

  private ReportingProjectionOutboxTransactionService service;

  @BeforeEach
  void setUp() {
    service =
        new ReportingProjectionOutboxTransactionService(
            repository,
            new ReportingProjectionOutboxProperties(),
            Clock.fixed(Instant.parse("2026-07-12T00:00:00Z"), ZoneOffset.UTC));
  }

  @Test
  void claim_shouldPersistProcessingBeforeReturningDelivery() {
    ReportingProjectionOutbox outbox = outbox();
    when(repository.findByIdForUpdate(1L)).thenReturn(Optional.of(outbox));

    ReportingProjectionDelivery delivery = service.claim(1L);

    assertEquals(1L, delivery.outboxId());
    assertEquals(ReportingProjectionType.GAME, delivery.projectionType());
    assertEquals(ReportingProjectionOutboxStatus.PROCESSING, outbox.getStatus());
  }

  @Test
  void claim_shouldReturnNullForMissingItem() {
    assertNull(service.claim(null));
  }

  @Test
  void completionMethods_shouldFinalizeOnlyClaimedItem() {
    ReportingProjectionOutbox processed = outbox();
    processed.markProcessing(OffsetDateTime.parse("2026-07-12T00:00:00Z"));
    when(repository.findByIdForUpdate(1L)).thenReturn(Optional.of(processed));
    service.markProcessed(1L);
    assertEquals(ReportingProjectionOutboxStatus.PROCESSED, processed.getStatus());

    ReportingProjectionOutbox failed = outbox();
    failed.markProcessing(OffsetDateTime.parse("2026-07-12T00:00:00Z"));
    when(repository.findByIdForUpdate(2L)).thenReturn(Optional.of(failed));
    service.markFailed(2L, "down");
    assertEquals(ReportingProjectionOutboxStatus.FAILED, failed.getStatus());
    assertEquals(1, failed.getAttemptCount());
  }

  private ReportingProjectionOutbox outbox() {
    ReportingProjectionOutbox outbox =
        new ReportingProjectionOutbox(
            ReportingProjectionType.GAME,
            "game:10",
            "{}",
            OffsetDateTime.parse("2026-07-12T00:00:00Z"));
    ReflectionTestUtils.setField(outbox, "id", 1L);
    return outbox;
  }
}

package com.ticketwar.backend.integration.reportingservice.outbox;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Pageable;

@ExtendWith(MockitoExtension.class)
class ReportingProjectionOutboxProcessorTest {

  private static final OffsetDateTime NOW = OffsetDateTime.parse("2026-07-12T00:00:00Z");

  @Mock private ReportingProjectionOutboxRepository repository;
  @Mock private ReportingProjectionOutboxItemProcessor itemProcessor;

  private ReportingProjectionOutboxProperties properties;
  private ReportingProjectionOutboxProcessor processor;

  @BeforeEach
  void setUp() {
    properties = new ReportingProjectionOutboxProperties();
    processor =
        new ReportingProjectionOutboxProcessor(
            repository,
            itemProcessor,
            properties,
            Clock.fixed(Instant.parse("2026-07-12T00:00:00Z"), ZoneOffset.UTC));
  }

  @Test
  void processDue_shouldCountOnlySuccessfullyDeliveredItems() {
    when(repository.findDueIds(any(), eq(NOW), any(Pageable.class))).thenReturn(List.of(1L, 2L));
    when(itemProcessor.processOne(1L)).thenReturn(true);
    when(itemProcessor.processOne(2L)).thenReturn(false);

    assertEquals(1, processor.processDue());
  }

  @Test
  void recoverTimedOutProcessing_shouldDelegateConfiguredBoundary() {
    properties.setProcessingTimeoutSeconds(60);
    when(repository.recoverTimedOutProcessing(
            ReportingProjectionOutboxStatus.PROCESSING,
            ReportingProjectionOutboxStatus.FAILED,
            NOW.minusSeconds(60),
            NOW,
            "Reporting projection processing timed out."))
        .thenReturn(2);

    assertEquals(2, processor.recoverTimedOutProcessing());
    verify(repository)
        .recoverTimedOutProcessing(
            ReportingProjectionOutboxStatus.PROCESSING,
            ReportingProjectionOutboxStatus.FAILED,
            NOW.minusSeconds(60),
            NOW,
            "Reporting projection processing timed out.");
  }
}

package com.ticketwar.backend.integration.notificationservice.outbox;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.ticketwar.backend.integration.notificationservice.ExternalNotificationPreferenceSyncRequest;
import com.ticketwar.backend.integration.notificationservice.ExternalNotificationServiceClient;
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

@ExtendWith(MockitoExtension.class)
class NotificationPreferenceProjectionOutboxProcessorTest {

  @Mock private NotificationPreferenceProjectionOutboxRepository repository;
  @Mock private NotificationPreferenceProjectionOutboxTransactionService transactionService;
  @Mock private ExternalNotificationServiceClient client;

  private NotificationPreferenceProjectionOutboxProcessor processor;
  private ObjectMapper objectMapper;

  @BeforeEach
  void setUp() {
    objectMapper = new ObjectMapper().registerModule(new JavaTimeModule());
    processor =
        new NotificationPreferenceProjectionOutboxProcessor(
            repository,
            transactionService,
            new NotificationPreferenceProjectionOutboxProperties(),
            client,
            Clock.fixed(Instant.parse("2026-07-12T00:00:00Z"), ZoneOffset.UTC));
  }

  @Test
  void processOne_shouldDeliverAndMarkProcessed() throws Exception {
    NotificationPreferenceProjectionDelivery delivery = delivery();
    when(transactionService.claim(1L)).thenReturn(delivery);

    boolean processed = processor.processOne(1L);

    assertTrue(processed);
    verify(client)
        .syncPreference(org.mockito.ArgumentMatchers.eq(10L), org.mockito.ArgumentMatchers.any());
    verify(transactionService).markProcessed(1L);
  }

  @Test
  void processOne_shouldMarkFailedWhenNotificationServiceIsUnavailable() throws Exception {
    NotificationPreferenceProjectionDelivery delivery = delivery();
    when(transactionService.claim(1L)).thenReturn(delivery);
    doThrow(new IllegalStateException("notification unavailable"))
        .when(client)
        .syncPreference(org.mockito.ArgumentMatchers.eq(10L), org.mockito.ArgumentMatchers.any());

    boolean processed = processor.processOne(1L);

    assertFalse(processed);
    verify(transactionService).markFailed(1L, "notification unavailable");
  }

  @Test
  void processOne_shouldSkipWhenClaimFails() {
    assertFalse(processor.processOne(1L));
  }

  @Test
  void processDue_shouldScanConfiguredBatch() {
    when(repository.findDueIds(anyList(), any(), any())).thenReturn(List.of(1L));

    int processed = processor.processDue();

    assertEquals(0, processed);
    verify(transactionService).claim(1L);
  }

  @Test
  void recoverTimedOutProcessing_shouldDelegateBulkRecovery() {
    when(repository.recoverTimedOutProcessing(any(), any(), any(), any(), any())).thenReturn(2);

    assertEquals(2, processor.recoverTimedOutProcessing());
    verify(repository)
        .recoverTimedOutProcessing(
            eq(NotificationPreferenceProjectionOutboxStatus.PROCESSING),
            eq(NotificationPreferenceProjectionOutboxStatus.FAILED),
            any(),
            any(),
            any());
  }

  private NotificationPreferenceProjectionDelivery delivery() throws Exception {
    OffsetDateTime updatedAt = OffsetDateTime.parse("2026-07-12T00:00:00Z");
    String payload =
        objectMapper.writeValueAsString(
            new ExternalNotificationPreferenceSyncRequest(
                true, true, "01012345678", true, true, true, true, true, updatedAt));
    return new NotificationPreferenceProjectionDelivery(1L, 10L, payload);
  }
}

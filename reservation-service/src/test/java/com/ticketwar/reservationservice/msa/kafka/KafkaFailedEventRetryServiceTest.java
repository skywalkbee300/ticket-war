package com.ticketwar.reservationservice.msa.kafka;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.OffsetDateTime;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class KafkaFailedEventRetryServiceTest {

  @Mock private KafkaFailedEventStore failedEventStore;
  @Mock private KafkaReservationEventConsumer consumer;
  @Mock private KafkaEventMetrics metrics;

  private KafkaFailedEventRetryService retryService;

  @BeforeEach
  void setUp() {
    retryService = new KafkaFailedEventRetryService(failedEventStore, consumer, metrics);
  }

  @Test
  void retry_shouldMarkResolvedWhenConsumerProcessesRawMessage() throws Exception {
    KafkaFailedEventRecord record = failedEvent(1L, "evt-1", "payment.succeeded.v1");
    when(failedEventStore.markReprocessing(1L)).thenReturn(true);
    when(consumer.consume(record.rawMessage())).thenReturn(true);

    KafkaFailedEventRetryResponse response = retryService.retry(record);

    assertThat(response.processed()).isTrue();
    assertThat(response.status()).isEqualTo("RESOLVED");
    verify(consumer).consume(record.rawMessage());
    verify(failedEventStore).markResolved(1L);
    verify(metrics).recordConsumerRetry("reservation-service", "payment.succeeded.v1", true);
  }

  @Test
  void retry_shouldReturnFailedWhenConsumerFailsAgain() throws Exception {
    KafkaFailedEventRecord record = failedEvent(2L, "evt-2", "payment.failed.v1");
    when(failedEventStore.markReprocessing(2L)).thenReturn(true);
    org.mockito.Mockito.doThrow(new IllegalStateException("still broken"))
        .when(consumer)
        .consume(record.rawMessage());

    KafkaFailedEventRetryResponse response = retryService.retry(record);

    assertThat(response.processed()).isFalse();
    assertThat(response.status()).isEqualTo("FAILED");
    assertThat(response.message()).isEqualTo("still broken");
    verify(failedEventStore).markRetryFailed(2L, "still broken");
    verify(metrics).recordConsumerRetry("reservation-service", "payment.failed.v1", false);
  }

  @Test
  void retry_shouldReturnFailedWhenConsumerCannotAcquireInboxLease() throws Exception {
    KafkaFailedEventRecord record = failedEvent(3L, "evt-3", "payment.succeeded.v1");
    when(failedEventStore.markReprocessing(3L)).thenReturn(true);
    when(consumer.consume(record.rawMessage())).thenReturn(false);

    KafkaFailedEventRetryResponse response = retryService.retry(record);

    assertThat(response.processed()).isFalse();
    assertThat(response.status()).isEqualTo("FAILED");
    assertThat(response.message()).contains("inbox lease was not granted");
    verify(failedEventStore)
        .markRetryFailed(3L, "Event was not reprocessed because the inbox lease was not granted.");
    verify(metrics).recordConsumerRetry("reservation-service", "payment.succeeded.v1", false);
  }

  @Test
  void retry_shouldSkipWhenFailedEventIsAlreadyBeingReprocessed() {
    KafkaFailedEventRecord record = failedEvent(4L, "evt-4", "payment.succeeded.v1");
    when(failedEventStore.markReprocessing(4L)).thenReturn(false);

    KafkaFailedEventRetryResponse response = retryService.retry(record);

    assertThat(response.processed()).isFalse();
    assertThat(response.status()).isEqualTo("FAILED");
    assertThat(response.message()).isEqualTo("Event is not retryable in its current state.");
  }

  private KafkaFailedEventRecord failedEvent(Long id, String eventId, String eventType) {
    return new KafkaFailedEventRecord(
        id,
        eventId,
        eventType,
        1,
        "PAYMENT",
        "payment-1",
        "dedupe-1",
        "reservation-service",
        KafkaFailedEventStatus.FAILED,
        "trace-1",
        "{}",
        "{\"eventId\":\"" + eventId + "\",\"eventType\":\"" + eventType + "\"}",
        "boom",
        1,
        0,
        OffsetDateTime.parse("2026-07-10T12:00:00Z"),
        null,
        null,
        OffsetDateTime.parse("2026-07-10T12:00:00Z"),
        OffsetDateTime.parse("2026-07-10T12:00:00Z"));
  }
}

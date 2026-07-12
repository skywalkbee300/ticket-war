package com.ticketwar.reportingservice.msa.kafka;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class KafkaReportingEventConsumerTest {

  @Mock private KafkaConsumerInboxStore inboxStore;
  @Mock private KafkaFailedEventStore failedEventStore;
  @Mock private KafkaEventMetrics metrics;
  @Mock private ReportingEventProjectionStore projectionStore;

  private KafkaReportingEventConsumer consumer;

  @BeforeEach
  void setUp() {
    consumer =
        new KafkaReportingEventConsumer(
            new ObjectMapper(), inboxStore, failedEventStore, metrics, projectionStore);
  }

  @Test
  void consume_shouldResolveFailureAfterSuccessfulProjection() throws Exception {
    when(inboxStore.start(any(KafkaDomainEventEnvelope.class), eq("reporting-service")))
        .thenReturn(true);

    boolean processed = consumer.consume(validMessage());

    assertThat(processed).isTrue();
    verify(projectionStore).project(any(KafkaDomainEventEnvelope.class));
    verify(failedEventStore).resolveByEventId("pay-evt-1");
  }

  @Test
  void consume_shouldTreatAlreadyProcessedInboxAsResolved() throws Exception {
    when(inboxStore.start(any(KafkaDomainEventEnvelope.class), eq("reporting-service")))
        .thenReturn(false);
    when(inboxStore.isProcessed("pay-evt-1", "reporting-service")).thenReturn(true);

    boolean processed = consumer.consume(validMessage());

    assertThat(processed).isTrue();
    verify(failedEventStore).resolveByEventId("pay-evt-1");
  }

  @Test
  void consume_shouldRecordMalformedMessageForOperations() {
    when(failedEventStore.recordUnparseableFailure(eq("not-json"), contains("Unrecognized token")))
        .thenReturn(true);

    assertThatThrownBy(() -> consumer.consume("not-json"))
        .isInstanceOf(com.fasterxml.jackson.core.JsonProcessingException.class);

    verify(metrics).recordConsumerFailed("reporting-service", "invalid.kafka.message.v1");
    verify(metrics).recordConsumerFailedEvent("reporting-service", "invalid.kafka.message.v1");
  }

  private String validMessage() {
    return """
        {
          "eventId": "pay-evt-1",
          "eventType": "payment.succeeded.v1",
          "eventVersion": 1,
          "aggregateType": "PAYMENT",
          "aggregateId": "pay_1",
          "payload": {}
        }
        """;
  }
}

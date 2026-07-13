package com.ticketwar.paymentservice.saga;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.OffsetDateTime;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class KafkaPaymentSagaEventConsumerTest {

  @Mock private PaymentSagaStore sagaStore;
  @Mock private PaymentSagaCoordinator coordinator;

  private KafkaPaymentSagaEventConsumer consumer;

  @BeforeEach
  void setUp() {
    consumer =
        new KafkaPaymentSagaEventConsumer(
            new ObjectMapper().findAndRegisterModules(), sagaStore, coordinator);
  }

  @Test
  void consume_shouldProcessSupportedEventOnce() throws Exception {
    String message = message("reservation.confirmed.v1");
    when(sagaStore.claimEvent("event-1", "reservation.confirmed.v1", message, occurredAt()))
        .thenReturn(true);
    when(coordinator.process(
            org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.eq(message)))
        .thenReturn("pay-1");

    assertThat(consumer.consume(message)).isTrue();

    verify(sagaStore).markEventProcessed("event-1", "pay-1", occurredAt());
  }

  @Test
  void consume_shouldIgnoreUnrelatedEventWithoutClaimingIt() throws Exception {
    assertThat(consumer.consume(message("notification.sent.v1"))).isFalse();

    verify(sagaStore, never())
        .claimEvent(
            org.mockito.ArgumentMatchers.any(),
            org.mockito.ArgumentMatchers.any(),
            org.mockito.ArgumentMatchers.any(),
            org.mockito.ArgumentMatchers.any());
  }

  @Test
  void consume_shouldKeepFailedEventForRetry() throws Exception {
    String message = message("ticket.issued.v1");
    when(sagaStore.claimEvent("event-1", "ticket.issued.v1", message, occurredAt()))
        .thenReturn(true);
    when(coordinator.process(
            org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.eq(message)))
        .thenThrow(new IllegalStateException("ticket projection unavailable"));

    assertThatThrownBy(() -> consumer.consume(message))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("ticket projection unavailable");

    verify(sagaStore)
        .markEventFailed("event-1", null, "ticket projection unavailable", occurredAt());
  }

  private String message(String eventType) {
    return "{\"eventId\":\"event-1\",\"eventType\":\""
        + eventType
        + "\",\"eventVersion\":1,\"occurredAt\":\"2026-07-13T00:00:00Z\","
        + "\"producer\":\"reservation-service\",\"aggregateType\":\"RESERVATION\","
        + "\"aggregateId\":\"20\",\"dedupeKey\":\"dedupe-1\",\"traceId\":\"trace-1\","
        + "\"payload\":{\"sourcePaymentRequestId\":\"pay-1\"}}";
  }

  private OffsetDateTime occurredAt() {
    return OffsetDateTime.parse("2026-07-13T00:00:00Z");
  }
}

package com.ticketwar.paymentservice.saga;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.*;
import org.junit.jupiter.api.*;

class KafkaPaymentSagaEventConsumerTest {
  private final PaymentSagaStore store = mock(PaymentSagaStore.class);
  private final PaymentSagaCoordinator coordinator = mock(PaymentSagaCoordinator.class);
  private final OffsetDateTime now = OffsetDateTime.parse("2026-12-01T00:00:00Z");
  private final KafkaPaymentSagaEventConsumer consumer =
      new KafkaPaymentSagaEventConsumer(
          new ObjectMapper().findAndRegisterModules(),
          store,
          coordinator,
          Clock.fixed(now.toInstant(), ZoneOffset.UTC));

  private String message(String type) {
    return "{\"eventId\":\"evt\",\"eventType\":\""
        + type
        + "\",\"occurredAt\":\"2026-07-01T00:00:00Z\",\"payload\":{}}";
  }

  @Test
  void processesWithLocalClockNotOldEventTimestamp() throws Exception {
    when(store.claimEvent(eq("evt"), anyString(), anyString(), eq(now), anyString()))
        .thenReturn(true);
    when(coordinator.process(any(), any())).thenReturn("pay");
    assertThat(consumer.consume(message("ticket.issued.v1"))).isTrue();
    verify(store).markEventProcessed(eq("evt"), eq("pay"), eq(now), anyString());
  }

  @Test
  void busyLeaseIsNotAcknowledgedAsDuplicate() {
    assertThatThrownBy(() -> consumer.consume(message("ticket.issued.v1")))
        .hasMessageContaining("still being processed");
    verifyNoInteractions(coordinator);
  }

  @Test
  void completedEventIsSkipped() throws Exception {
    when(store.isEventProcessed("evt")).thenReturn(true);
    assertThat(consumer.consume(message("ticket.issued.v1"))).isFalse();
    verifyNoInteractions(coordinator);
  }

  @Test
  void failuresRetainTheClaimToken() {
    when(store.claimEvent(eq("evt"), anyString(), anyString(), eq(now), anyString()))
        .thenReturn(true);
    when(coordinator.process(any(), any())).thenThrow(new IllegalStateException("down"));
    assertThatThrownBy(() -> consumer.consume(message("ticket.issued.v1"))).hasMessage("down");
    var lease = org.mockito.ArgumentCaptor.forClass(String.class);
    verify(store).claimEvent(eq("evt"), anyString(), anyString(), eq(now), lease.capture());
    verify(store).markEventFailed("evt", null, "down", now, lease.getValue());
  }

  @Test
  void unrelatedEventDoesNotAcquireLease() throws Exception {
    assertThat(consumer.consume(message("notification.sent.v1"))).isFalse();
    verifyNoInteractions(store, coordinator);
  }
}

package com.ticketwar.paymentservice.saga;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.time.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;

class SagaEventRecoveryWorkerTest {
  @Test
  void disabledWorkerDoesNotReadLedger() {
    var jdbc = mock(NamedParameterJdbcTemplate.class);
    var consumer = mock(KafkaPaymentSagaEventConsumer.class);
    new SagaEventRecoveryWorker(
            jdbc, consumer, new PaymentSagaWatchdogProperties(), Clock.systemUTC())
        .recoverAbandonedEvents();
    verifyNoInteractions(jdbc, consumer);
  }

  @Test
  void abandonedEventsAreRetriedIndependently() throws Exception {
    var jdbc = mock(NamedParameterJdbcTemplate.class);
    var consumer = mock(KafkaPaymentSagaEventConsumer.class);
    var p = new PaymentSagaWatchdogProperties();
    p.setEnabled(true);
    when(jdbc.queryForList(anyString(), anyMap(), eq(String.class)))
        .thenReturn(List.of("first", "second"));
    when(consumer.consume("first")).thenThrow(new IllegalStateException("unavailable"));
    new SagaEventRecoveryWorker(
            jdbc, consumer, p, Clock.fixed(Instant.parse("2026-12-01T00:00:00Z"), ZoneOffset.UTC))
        .recoverAbandonedEvents();
    verify(consumer).consume("second");
  }
}

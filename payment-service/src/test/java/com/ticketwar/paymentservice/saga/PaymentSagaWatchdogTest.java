package com.ticketwar.paymentservice.saga;

import static org.mockito.Mockito.never;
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

@ExtendWith(MockitoExtension.class)
class PaymentSagaWatchdogTest {

  private static final Clock CLOCK =
      Clock.fixed(Instant.parse("2026-07-13T00:10:00Z"), ZoneOffset.UTC);

  @Mock private PaymentSagaStore sagaStore;
  private PaymentSagaWatchdogProperties properties;
  private PaymentSagaWatchdog watchdog;

  @BeforeEach
  void setUp() {
    properties = new PaymentSagaWatchdogProperties();
    watchdog = new PaymentSagaWatchdog(sagaStore, properties, CLOCK);
  }

  @Test
  void detectStaleSagas_shouldDoNothingWhenDisabled() {
    watchdog.detectStaleSagas();

    verify(sagaStore, never())
        .findStaleActive(org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.anyInt());
  }

  @Test
  void detectStaleSagas_shouldMoveTimedOutSagaToManualRecovery() {
    properties.setEnabled(true);
    properties.setStaleAfterSeconds(300);
    properties.setBatchSize(50);
    OffsetDateTime now = OffsetDateTime.now(CLOCK);
    PaymentSagaRecord saga =
        new PaymentSagaRecord(
            1L,
            "pay-1",
            2L,
            3L,
            4L,
            5L,
            null,
            PaymentSagaStatus.WAITING_TICKET,
            "TICKET_ISSUE",
            "evt-1",
            "reservation.confirmed.v1",
            "{}",
            null,
            null,
            0,
            0,
            now.minusMinutes(10),
            now.minusMinutes(10),
            null,
            null);
    when(sagaStore.findStaleActive(now.minusMinutes(5), 50)).thenReturn(List.of(saga));

    watchdog.detectStaleSagas();

    verify(sagaStore)
        .markManualRequired(
            "pay-1",
            "saga-watchdog",
            "Saga timed out at step TICKET_ISSUE",
            "evt-1",
            "reservation.confirmed.v1",
            "{}",
            now);
  }
}

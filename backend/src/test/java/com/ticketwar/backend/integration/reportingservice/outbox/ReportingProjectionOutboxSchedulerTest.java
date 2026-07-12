package com.ticketwar.backend.integration.reportingservice.outbox;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.ticketwar.backend.integration.reportingservice.ExternalReportingServiceProperties;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class ReportingProjectionOutboxSchedulerTest {

  @Mock private ReportingProjectionOutboxProcessor processor;

  private ExternalReportingServiceProperties properties;
  private ReportingProjectionOutboxScheduler scheduler;

  @BeforeEach
  void setUp() {
    properties = new ExternalReportingServiceProperties();
    scheduler = new ReportingProjectionOutboxScheduler(properties, processor);
  }

  @Test
  void process_shouldStopDeliveryWhenProjectionCutoverIsDisabled() {
    properties.setProjectionSyncEnabled(false);

    scheduler.process();

    verifyNoInteractions(processor);
  }

  @Test
  void process_shouldRecoverAndDeliverWhenProjectionCutoverIsEnabled() {
    properties.setProjectionSyncEnabled(true);
    when(processor.recoverTimedOutProcessing()).thenReturn(1);
    when(processor.processDue()).thenReturn(2);

    scheduler.process();

    verify(processor).recoverTimedOutProcessing();
    verify(processor).processDue();
  }

  @Test
  void process_shouldIsolateScanFailureFromSchedulerThread() {
    properties.setProjectionSyncEnabled(true);
    doThrow(new IllegalStateException("database unavailable"))
        .when(processor)
        .recoverTimedOutProcessing();

    assertDoesNotThrow(scheduler::process);

    verify(processor, never()).processDue();
  }
}

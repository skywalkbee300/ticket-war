package com.ticketwar.backend.integration.reportingservice.outbox;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.ticketwar.backend.integration.reportingservice.ExternalReportingGameProjectionRequest;
import com.ticketwar.backend.integration.reportingservice.ExternalReportingServiceClient;
import java.time.OffsetDateTime;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class ReportingProjectionOutboxItemProcessorTest {

  @Mock private ReportingProjectionOutboxTransactionService transactionService;
  @Mock private ExternalReportingServiceClient client;

  private ReportingProjectionOutboxItemProcessor processor;
  private ObjectMapper objectMapper;

  @BeforeEach
  void setUp() {
    objectMapper = new ObjectMapper().registerModule(new JavaTimeModule());
    processor = new ReportingProjectionOutboxItemProcessor(transactionService, client);
  }

  @Test
  void processOne_shouldDeliverOutsideClaimTransactionAndMarkProcessed() throws Exception {
    ReportingProjectionDelivery delivery = gameDelivery();
    when(transactionService.claim(1L)).thenReturn(delivery);

    boolean processed = processor.processOne(1L);

    assertTrue(processed);
    verify(client).syncGame(org.mockito.ArgumentMatchers.any());
    verify(transactionService).markProcessed(1L);
  }

  @Test
  void processOne_shouldScheduleRetryWithoutThrowingWhenRemoteServiceFails() throws Exception {
    ReportingProjectionDelivery delivery = gameDelivery();
    when(transactionService.claim(1L)).thenReturn(delivery);
    doThrow(new IllegalStateException("reporting unavailable"))
        .when(client)
        .syncGame(org.mockito.ArgumentMatchers.any());

    boolean processed = processor.processOne(1L);

    assertFalse(processed);
    verify(transactionService).markFailed(1L, "reporting unavailable");
  }

  @Test
  void processOne_shouldSkipWhenClaimFails() {
    assertFalse(processor.processOne(1L));
  }

  private ReportingProjectionDelivery gameDelivery() throws Exception {
    OffsetDateTime now = OffsetDateTime.parse("2026-07-12T00:00:00Z");
    String payload =
        objectMapper.writeValueAsString(
            new ExternalReportingGameProjectionRequest(
                10L, "Home", "Away", "Stadium", now.plusDays(1), "SCHEDULED", 10080L, 10L, now));
    return new ReportingProjectionDelivery(1L, ReportingProjectionType.GAME, payload);
  }
}

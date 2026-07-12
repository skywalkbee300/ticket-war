package com.ticketwar.backend.integration.reportingservice.outbox;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.ticketwar.backend.integration.reportingservice.ExternalReportingGameProjectionRequest;
import com.ticketwar.backend.integration.reportingservice.ExternalReportingServiceClient;
import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class ReportingProjectionOutboxItemProcessorTest {

  @Mock private ReportingProjectionOutboxRepository repository;
  @Mock private ExternalReportingServiceClient client;

  private ReportingProjectionOutboxItemProcessor processor;
  private ReportingProjectionOutboxProperties properties;
  private ObjectMapper objectMapper;

  @BeforeEach
  void setUp() {
    properties = new ReportingProjectionOutboxProperties();
    objectMapper = new ObjectMapper().registerModule(new JavaTimeModule());
    processor =
        new ReportingProjectionOutboxItemProcessor(
            repository,
            properties,
            client,
            Clock.fixed(Instant.parse("2026-07-12T00:00:00Z"), ZoneOffset.UTC));
  }

  @Test
  void processOne_shouldDeliverAndMarkProcessed() throws Exception {
    ReportingProjectionOutbox item = gameItem();
    when(repository.findByIdForUpdate(1L)).thenReturn(Optional.of(item));

    boolean processed = processor.processOne(1L);

    assertTrue(processed);
    assertEquals(ReportingProjectionOutboxStatus.PROCESSED, item.getStatus());
    verify(client).syncGame(org.mockito.ArgumentMatchers.any());
  }

  @Test
  void processOne_shouldScheduleRetryWithoutThrowingWhenRemoteServiceFails() throws Exception {
    ReportingProjectionOutbox item = gameItem();
    when(repository.findByIdForUpdate(1L)).thenReturn(Optional.of(item));
    doThrow(new IllegalStateException("reporting unavailable"))
        .when(client)
        .syncGame(org.mockito.ArgumentMatchers.any());

    boolean processed = processor.processOne(1L);

    assertFalse(processed);
    assertEquals(ReportingProjectionOutboxStatus.FAILED, item.getStatus());
    assertEquals(1, item.getAttemptCount());
    assertEquals("reporting unavailable", item.getLastError());
  }

  private ReportingProjectionOutbox gameItem() throws Exception {
    OffsetDateTime now = OffsetDateTime.parse("2026-07-12T00:00:00Z");
    String payload =
        objectMapper.writeValueAsString(
            new ExternalReportingGameProjectionRequest(
                10L, "Home", "Away", "Stadium", now.plusDays(1), "SCHEDULED", 10080L, 10L, now));
    ReportingProjectionOutbox item =
        new ReportingProjectionOutbox(ReportingProjectionType.GAME, "game:10", payload, now);
    ReflectionTestUtils.setField(item, "id", 1L);
    return item;
  }
}

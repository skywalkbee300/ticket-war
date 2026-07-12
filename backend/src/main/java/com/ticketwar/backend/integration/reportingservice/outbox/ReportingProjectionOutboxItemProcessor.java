package com.ticketwar.backend.integration.reportingservice.outbox;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ticketwar.backend.integration.reportingservice.ExternalReportingGameProjectionRequest;
import com.ticketwar.backend.integration.reportingservice.ExternalReportingOperationalProjectionRequest;
import com.ticketwar.backend.integration.reportingservice.ExternalReportingSeatProjectionRequest;
import com.ticketwar.backend.integration.reportingservice.ExternalReportingServiceClient;
import java.time.Clock;
import java.time.OffsetDateTime;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ReportingProjectionOutboxItemProcessor {

  private final ReportingProjectionOutboxRepository repository;
  private final ReportingProjectionOutboxProperties properties;
  private final ExternalReportingServiceClient client;
  private final ObjectMapper objectMapper = new ObjectMapper().findAndRegisterModules();
  private final Clock clock;

  public ReportingProjectionOutboxItemProcessor(
      ReportingProjectionOutboxRepository repository,
      ReportingProjectionOutboxProperties properties,
      ExternalReportingServiceClient client,
      Clock clock) {
    this.repository = repository;
    this.properties = properties;
    this.client = client;
    this.clock = clock;
  }

  @Transactional(propagation = Propagation.REQUIRES_NEW)
  public boolean processOne(Long outboxId) {
    if (outboxId == null) {
      return false;
    }
    OffsetDateTime now = now();
    ReportingProjectionOutbox item = repository.findByIdForUpdate(outboxId).orElse(null);
    if (item == null || !item.isProcessable(now)) {
      return false;
    }
    try {
      item.markProcessing(now);
      deliver(item);
      item.markProcessed(now());
      return true;
    } catch (Exception exception) {
      item.markFailed(
          exception.getMessage(),
          now(),
          properties.getMaxRetryCount(),
          properties.getRetryDelaySeconds());
      return false;
    }
  }

  private void deliver(ReportingProjectionOutbox item) throws Exception {
    switch (item.getProjectionType()) {
      case GAME ->
          client.syncGame(
              objectMapper.readValue(
                  item.getPayloadJson(), ExternalReportingGameProjectionRequest.class));
      case SEATS ->
          client.syncSeats(
              objectMapper.readValue(
                  item.getPayloadJson(), ExternalReportingSeatProjectionRequest.class));
      case OPERATIONAL ->
          client.syncOperational(
              objectMapper.readValue(
                  item.getPayloadJson(), ExternalReportingOperationalProjectionRequest.class));
    }
  }

  private OffsetDateTime now() {
    return OffsetDateTime.now(clock);
  }
}

package com.ticketwar.backend.integration.reportingservice.outbox;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ticketwar.backend.integration.reportingservice.ExternalReportingGameProjectionRequest;
import com.ticketwar.backend.integration.reportingservice.ExternalReportingOperationalProjectionRequest;
import com.ticketwar.backend.integration.reportingservice.ExternalReportingSeatProjectionRequest;
import com.ticketwar.backend.integration.reportingservice.ExternalReportingServiceClient;
import org.springframework.stereotype.Service;

@Service
public class ReportingProjectionOutboxItemProcessor {

  private final ReportingProjectionOutboxTransactionService transactionService;
  private final ExternalReportingServiceClient client;
  private final ObjectMapper objectMapper = new ObjectMapper().findAndRegisterModules();

  public ReportingProjectionOutboxItemProcessor(
      ReportingProjectionOutboxTransactionService transactionService,
      ExternalReportingServiceClient client) {
    this.transactionService = transactionService;
    this.client = client;
  }

  public boolean processOne(Long outboxId) {
    ReportingProjectionDelivery delivery = transactionService.claim(outboxId);
    if (delivery == null) {
      return false;
    }
    try {
      deliver(delivery);
      transactionService.markProcessed(delivery.outboxId());
      return true;
    } catch (Exception exception) {
      transactionService.markFailed(delivery.outboxId(), exception.getMessage());
      return false;
    }
  }

  private void deliver(ReportingProjectionDelivery delivery) throws Exception {
    switch (delivery.projectionType()) {
      case GAME ->
          client.syncGame(
              objectMapper.readValue(
                  delivery.payloadJson(), ExternalReportingGameProjectionRequest.class));
      case SEATS ->
          client.syncSeats(
              objectMapper.readValue(
                  delivery.payloadJson(), ExternalReportingSeatProjectionRequest.class));
      case OPERATIONAL ->
          client.syncOperational(
              objectMapper.readValue(
                  delivery.payloadJson(), ExternalReportingOperationalProjectionRequest.class));
    }
  }
}

package com.ticketwar.backend.integration.reportingservice.outbox;

public enum ReportingProjectionOutboxStatus {
  PENDING,
  PROCESSING,
  FAILED,
  PROCESSED,
  DEAD_LETTER
}

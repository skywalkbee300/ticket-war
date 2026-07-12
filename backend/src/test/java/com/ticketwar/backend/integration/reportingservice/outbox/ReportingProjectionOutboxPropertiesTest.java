package com.ticketwar.backend.integration.reportingservice.outbox;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class ReportingProjectionOutboxPropertiesTest {

  @Test
  void setters_shouldClampUnsafeValues() {
    ReportingProjectionOutboxProperties properties = new ReportingProjectionOutboxProperties();

    properties.setScanMs(0);
    properties.setBatchSize(0);
    properties.setMaxRetryCount(0);
    properties.setRetryDelaySeconds(0);
    properties.setProcessingTimeoutSeconds(0);

    assertEquals(1000, properties.getScanMs());
    assertEquals(1, properties.getBatchSize());
    assertEquals(1, properties.getMaxRetryCount());
    assertEquals(1, properties.getRetryDelaySeconds());
    assertEquals(1, properties.getProcessingTimeoutSeconds());
  }
}

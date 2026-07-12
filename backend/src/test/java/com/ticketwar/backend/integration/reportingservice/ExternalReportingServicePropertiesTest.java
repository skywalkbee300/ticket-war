package com.ticketwar.backend.integration.reportingservice;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class ExternalReportingServicePropertiesTest {

  @Test
  void properties_shouldNormalizeConfiguredValuesAndPreserveDefaultsForBlankValues() {
    ExternalReportingServiceProperties properties = new ExternalReportingServiceProperties();
    assertFalse(properties.isProjectionSyncEnabled());
    assertEquals("http://localhost:18082", properties.getBaseUrl());
    assertEquals("X-Internal-Service-Token", properties.getInternalApiTokenHeader());
    assertFalse(properties.hasInternalApiToken());

    properties.setProjectionSyncEnabled(true);
    properties.setBaseUrl(" http://reporting-service:18082 ");
    properties.setInternalApiToken(" reporting-token ");
    properties.setInternalApiTokenHeader(" X-Reporting-Token ");

    assertTrue(properties.isProjectionSyncEnabled());
    assertEquals("http://reporting-service:18082", properties.getBaseUrl());
    assertEquals("reporting-token", properties.getInternalApiToken());
    assertEquals("X-Reporting-Token", properties.getInternalApiTokenHeader());
    assertTrue(properties.hasInternalApiToken());

    properties.setBaseUrl(" ");
    properties.setInternalApiTokenHeader(null);
    assertEquals("http://reporting-service:18082", properties.getBaseUrl());
    assertEquals("X-Reporting-Token", properties.getInternalApiTokenHeader());
  }
}

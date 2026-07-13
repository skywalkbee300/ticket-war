package com.ticketwar.backend.msa.ops;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Duration;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;

class MsaKafkaOpsPropertiesTest {

  @Test
  void properties_shouldMonitorPaymentSagaConsumerByDefault() {
    MsaKafkaOpsProperties properties = new MsaKafkaOpsProperties();

    assertTrue(properties.getGroupIds().contains("payment-saga-service"));
  }

  @Test
  void properties_shouldNormalizeOperationalBoundsAndNullCollections() {
    MsaKafkaOpsProperties properties = new MsaKafkaOpsProperties();

    properties.setEnabled(true);
    properties.setBootstrapServers("  kafka:9092  ");
    properties.setBootstrapServers(" ");
    properties.setTimeout(Duration.ZERO);
    properties.setTimeout(Duration.ofMinutes(1));
    properties.setGroupIds(null);
    properties.setServices(null);

    assertTrue(properties.isEnabled());
    assertEquals("kafka:9092", properties.getBootstrapServers());
    assertEquals(Duration.ofSeconds(30), properties.getTimeout());
    assertTrue(properties.getGroupIds().isEmpty());
    assertTrue(properties.getServices().isEmpty());

    properties.setTimeout(Duration.ofSeconds(2));
    properties.setGroupIds(List.of("reservation-service"));
    properties.setServices(Arrays.asList(null, usableTarget()));

    assertEquals(Duration.ofSeconds(2), properties.getTimeout());
    assertEquals(List.of("reservation-service"), properties.getGroupIds());
    assertEquals(1, properties.getServices().size());
  }

  @Test
  void serviceTarget_shouldRequireNameUrlAndToken_andPreserveDefaultHeader() {
    MsaKafkaOpsProperties.ServiceTarget target = new MsaKafkaOpsProperties.ServiceTarget();

    assertFalse(target.isUsable());
    target.setName("ticket-service");
    target.setBaseUrl("http://ticket-service:18085");
    target.setToken("ticket-token");
    target.setTokenHeader(" ");

    assertTrue(target.isUsable());
    assertEquals("ticket-service", target.getName());
    assertEquals("http://ticket-service:18085", target.getBaseUrl());
    assertEquals("ticket-token", target.getToken());
    assertEquals("X-Internal-Service-Token", target.getTokenHeader());

    target.setTokenHeader("X-Ticket-Token");
    assertEquals("X-Ticket-Token", target.getTokenHeader());
  }

  private MsaKafkaOpsProperties.ServiceTarget usableTarget() {
    MsaKafkaOpsProperties.ServiceTarget target = new MsaKafkaOpsProperties.ServiceTarget();
    target.setName("reservation-service");
    target.setBaseUrl("http://reservation-service:18084");
    target.setToken("reservation-token");
    return target;
  }
}

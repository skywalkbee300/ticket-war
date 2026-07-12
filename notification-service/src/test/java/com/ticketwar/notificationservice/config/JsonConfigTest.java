package com.ticketwar.notificationservice.config;

import static org.junit.jupiter.api.Assertions.assertNotNull;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;

class JsonConfigTest {

  @Test
  void objectMapper_shouldBeAvailableForKafkaAndOutboxComponents() {
    try (AnnotationConfigApplicationContext context =
        new AnnotationConfigApplicationContext(JsonConfig.class)) {
      assertNotNull(context.getBean(ObjectMapper.class));
    }
  }
}

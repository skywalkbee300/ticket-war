package com.ticketwar.reservationservice.health;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.Map;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/health")
public class HealthController {

  private final JdbcTemplate jdbcTemplate;
  private final Clock clock;

  public HealthController(JdbcTemplate jdbcTemplate, Clock clock) {
    this.jdbcTemplate = jdbcTemplate;
    this.clock = clock;
  }

  @GetMapping
  public Map<String, Object> health() {
    jdbcTemplate.queryForObject("SELECT 1", Integer.class);
    return Map.of(
        "status", "UP",
        "service", "reservation-service",
        "databaseStatus", "UP",
        "checkedAt", OffsetDateTime.now(clock).toString());
  }
}

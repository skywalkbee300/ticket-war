package com.ticketwar.reportingservice.health;

import java.time.Clock;
import java.time.OffsetDateTime;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class HealthController {

  private final Clock clock;
  private final JdbcTemplate jdbcTemplate;

  public HealthController(Clock clock, JdbcTemplate jdbcTemplate) {
    this.clock = clock;
    this.jdbcTemplate = jdbcTemplate;
  }

  @GetMapping("/api/v1/health")
  public HealthResponse health() {
    jdbcTemplate.queryForObject("SELECT 1", Integer.class);
    return new HealthResponse("ok", "reporting-service", "ok", OffsetDateTime.now(clock));
  }

  public record HealthResponse(
      String status, String service, String databaseStatus, OffsetDateTime checkedAt) {}
}

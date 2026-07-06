package com.ticketwar.notificationservice.health;

import java.time.Clock;
import java.time.OffsetDateTime;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class HealthController {

  private final Clock clock;

  public HealthController(Clock clock) {
    this.clock = clock;
  }

  @GetMapping("/api/v1/health")
  public HealthResponse health() {
    return new HealthResponse("ok", "notification-service", OffsetDateTime.now(clock));
  }

  public record HealthResponse(String status, String service, OffsetDateTime checkedAt) {}
}

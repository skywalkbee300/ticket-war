package com.ticketwar.backend.msa.ops;

import com.ticketwar.backend.global.security.AdminAuthorizationService;
import com.ticketwar.backend.global.security.Role;
import java.time.Clock;
import java.time.OffsetDateTime;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin/msa/kafka")
public class AdminMsaKafkaOpsController {

  private final AdminAuthorizationService authorizationService;
  private final MsaKafkaFailedEventClient failedEventClient;
  private final KafkaConsumerLagService consumerLagService;
  private final Clock clock;

  public AdminMsaKafkaOpsController(
      AdminAuthorizationService authorizationService,
      MsaKafkaFailedEventClient failedEventClient,
      KafkaConsumerLagService consumerLagService,
      Clock clock) {
    this.authorizationService = authorizationService;
    this.failedEventClient = failedEventClient;
    this.consumerLagService = consumerLagService;
    this.clock = clock;
  }

  @GetMapping
  public ResponseEntity<KafkaOpsOverviewResponse> overview(
      Authentication authentication, @RequestParam(defaultValue = "50") int limit) {
    authorizationService.requireAny(authentication, Role.OPS_ADMIN, Role.SUPER_ADMIN, Role.AUDITOR);
    int normalizedLimit = Math.max(1, Math.min(limit, 200));
    MsaKafkaFailedEventClient.FailedEventAggregation failures =
        failedEventClient.fetchFailedEvents(normalizedLimit);
    return ResponseEntity.ok(
        new KafkaOpsOverviewResponse(
            failures.items(),
            failures.unavailableServices(),
            consumerLagService.current(),
            OffsetDateTime.now(clock)));
  }

  @PostMapping("/failed-events/{serviceName}/{failedEventId}/retry")
  public ResponseEntity<MsaKafkaFailedEventClient.RetryResponse> retry(
      Authentication authentication,
      @PathVariable String serviceName,
      @PathVariable long failedEventId) {
    authorizationService.requireAny(authentication, Role.OPS_ADMIN, Role.SUPER_ADMIN);
    if (failedEventId < 1) {
      throw new IllegalArgumentException("Failed event ID must be positive.");
    }
    return ResponseEntity.ok(failedEventClient.retry(serviceName, failedEventId));
  }

  public record KafkaOpsOverviewResponse(
      java.util.List<MsaKafkaFailedEventClient.FailedEventItem> failedEvents,
      java.util.List<MsaKafkaFailedEventClient.ServiceFailure> unavailableServices,
      KafkaConsumerLagService.LagSnapshot consumerLag,
      OffsetDateTime observedAt) {}
}

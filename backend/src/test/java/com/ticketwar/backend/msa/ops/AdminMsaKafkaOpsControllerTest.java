package com.ticketwar.backend.msa.ops;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ticketwar.backend.global.security.AdminAuthorizationService;
import com.ticketwar.backend.global.security.Role;
import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;

class AdminMsaKafkaOpsControllerTest {

  private final AdminAuthorizationService authorizationService =
      org.mockito.Mockito.mock(AdminAuthorizationService.class);
  private final MsaKafkaFailedEventClient failedEventClient =
      org.mockito.Mockito.mock(MsaKafkaFailedEventClient.class);
  private final KafkaConsumerLagService lagService =
      org.mockito.Mockito.mock(KafkaConsumerLagService.class);
  private final Clock clock = Clock.fixed(Instant.parse("2026-07-13T01:00:00Z"), ZoneOffset.UTC);
  private final AdminMsaKafkaOpsController controller =
      new AdminMsaKafkaOpsController(authorizationService, failedEventClient, lagService, clock);

  @Test
  void overview_shouldClampLimitAndReturnPartialServiceFailures() {
    UsernamePasswordAuthenticationToken authentication =
        new UsernamePasswordAuthenticationToken(1L, null, List.of());
    MsaKafkaFailedEventClient.FailedEventAggregation failures =
        new MsaKafkaFailedEventClient.FailedEventAggregation(
            List.of(),
            List.of(new MsaKafkaFailedEventClient.ServiceFailure("ticket-service", "timeout")));
    KafkaConsumerLagService.LagSnapshot lag =
        new KafkaConsumerLagService.LagSnapshot(
            true, true, List.of(), null, OffsetDateTime.now(clock));
    when(failedEventClient.fetchFailedEvents(200)).thenReturn(failures);
    when(lagService.current()).thenReturn(lag);

    AdminMsaKafkaOpsController.KafkaOpsOverviewResponse response =
        controller.overview(authentication, 999).getBody();

    assertEquals(1, response.unavailableServices().size());
    assertEquals(OffsetDateTime.now(clock), response.observedAt());
    verify(authorizationService)
        .requireAny(authentication, Role.OPS_ADMIN, Role.SUPER_ADMIN, Role.AUDITOR);
  }

  @Test
  void retry_shouldDelegateToSelectedConsumerService() {
    UsernamePasswordAuthenticationToken authentication =
        new UsernamePasswordAuthenticationToken(1L, null, List.of());
    MsaKafkaFailedEventClient.RetryResponse retryResponse =
        new MsaKafkaFailedEventClient.RetryResponse(
            3L, "evt-3", "ticket-service", "RESOLVED", true, "Retry processed.");
    when(failedEventClient.retry("ticket-service", 3L)).thenReturn(retryResponse);

    assertEquals(retryResponse, controller.retry(authentication, "ticket-service", 3L).getBody());
    verify(authorizationService).requireAny(authentication, Role.OPS_ADMIN, Role.SUPER_ADMIN);
  }

  @Test
  void retry_shouldRejectNonPositiveFailedEventId() {
    UsernamePasswordAuthenticationToken authentication =
        new UsernamePasswordAuthenticationToken(1L, null, List.of());

    assertThrows(
        IllegalArgumentException.class,
        () -> controller.retry(authentication, "ticket-service", 0L));
  }
}

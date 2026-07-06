package com.ticketwar.backend.msa.event.consumer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ticketwar.backend.payment.event.dto.PaymentDomainEventPayload;
import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class DomainEventConsumerInboxServiceTest {

  private static final Clock FIXED_CLOCK =
      Clock.fixed(Instant.parse("2026-07-06T00:00:00Z"), ZoneOffset.UTC);

  @Mock private DomainEventConsumerInboxRepository inboxRepository;

  private DomainEventConsumerInboxService inboxService;

  @BeforeEach
  void setUp() {
    inboxService = new DomainEventConsumerInboxService(inboxRepository, FIXED_CLOCK);
  }

  @Test
  void process_shouldRunActionAndMarkProcessed_whenConsumerHasNotHandledEvent() {
    when(inboxRepository.findByEventIdAndConsumerNameForUpdate("evt-1", "ticket"))
        .thenReturn(Optional.empty());
    when(inboxRepository.save(any(DomainEventConsumerInbox.class)))
        .thenAnswer(invocation -> invocation.getArgument(0));
    AtomicInteger runCount = new AtomicInteger();

    inboxService.process(payload(), "ticket", runCount::incrementAndGet);

    assertEquals(1, runCount.get());
    ArgumentCaptor<DomainEventConsumerInbox> inboxCaptor =
        ArgumentCaptor.forClass(DomainEventConsumerInbox.class);
    verify(inboxRepository).save(inboxCaptor.capture());
    assertEquals(DomainEventConsumerInboxStatus.PROCESSED, inboxCaptor.getValue().getStatus());
    assertEquals(OffsetDateTime.now(FIXED_CLOCK), inboxCaptor.getValue().getProcessedAt());
  }

  @Test
  void process_shouldSkipAction_whenConsumerAlreadyProcessedEvent() {
    DomainEventConsumerInbox inbox = inbox();
    inbox.markProcessed(OffsetDateTime.now(FIXED_CLOCK));
    when(inboxRepository.findByEventIdAndConsumerNameForUpdate("evt-1", "ticket"))
        .thenReturn(Optional.of(inbox));
    AtomicInteger runCount = new AtomicInteger();

    inboxService.process(payload(), "ticket", runCount::incrementAndGet);

    assertEquals(0, runCount.get());
    verify(inboxRepository, never()).save(any());
  }

  @Test
  void process_shouldMarkFailedAndRethrow_whenConsumerActionFails() {
    DomainEventConsumerInbox inbox = inbox();
    when(inboxRepository.findByEventIdAndConsumerNameForUpdate("evt-1", "ticket"))
        .thenReturn(Optional.of(inbox));

    IllegalStateException exception =
        assertThrows(
            IllegalStateException.class,
            () ->
                inboxService.process(
                    payload(),
                    "ticket",
                    () -> {
                      throw new IllegalStateException("ticket-service down");
                    }));

    assertEquals("ticket-service down", exception.getMessage());
    assertEquals(DomainEventConsumerInboxStatus.FAILED, inbox.getStatus());
    assertEquals("ticket-service down", inbox.getLastError());
  }

  private DomainEventConsumerInbox inbox() {
    return new DomainEventConsumerInbox(
        "evt-1",
        "payment.succeeded.v1",
        1,
        "payment:pay-1:succeeded:v1",
        "ticket",
        OffsetDateTime.now(FIXED_CLOCK));
  }

  private PaymentDomainEventPayload payload() {
    return new PaymentDomainEventPayload(
        "evt-1",
        "payment.succeeded.v1",
        1,
        OffsetDateTime.now(FIXED_CLOCK),
        1L,
        "pay-1",
        2L,
        3L,
        4L,
        5L,
        120000,
        "SUCCESS",
        "ONLINE",
        null,
        null,
        null,
        "payment:pay-1:succeeded:v1",
        "trace-1");
  }
}

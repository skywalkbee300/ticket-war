package com.ticketwar.backend.payment.event.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ticketwar.backend.payment.event.config.PaymentDomainEventOutboxProperties;
import com.ticketwar.backend.payment.event.dto.PaymentDomainEventPayload;
import com.ticketwar.backend.payment.event.entity.PaymentDomainEventOutbox;
import com.ticketwar.backend.payment.event.entity.PaymentDomainEventStatus;
import com.ticketwar.backend.payment.event.entity.PaymentDomainEventType;
import com.ticketwar.backend.payment.event.repository.PaymentDomainEventOutboxRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class PaymentDomainEventOutboxItemProcessorTest {

  @Mock private PaymentDomainEventOutboxRepository outboxRepository;
  @Mock private PaymentDomainEventHandler eventHandler;

  private PaymentDomainEventOutboxItemProcessor processor;
  private PaymentDomainEventOutboxProperties properties;
  private ObjectMapper objectMapper;

  @BeforeEach
  void setUp() {
    properties = new PaymentDomainEventOutboxProperties();
    properties.setMaxRetryCount(2);
    properties.setRetryDelaySeconds(30);
    objectMapper = new ObjectMapper().findAndRegisterModules();
    Clock clock = Clock.fixed(Instant.parse("2026-07-06T00:00:00Z"), ZoneOffset.UTC);
    processor =
        new PaymentDomainEventOutboxItemProcessor(
            outboxRepository, eventHandler, properties, clock);
  }

  @Test
  void processOne_shouldHandleEventAndMarkProcessed() throws Exception {
    PaymentDomainEventOutbox outbox = outbox(payload(PaymentDomainEventType.PAYMENT_SUCCEEDED));
    when(outboxRepository.findByIdForUpdate(100L)).thenReturn(Optional.of(outbox));

    boolean processed = processor.processOne(100L);

    assertTrue(processed);
    assertEquals(PaymentDomainEventStatus.PROCESSED, outbox.getStatus());
    assertEquals(OffsetDateTime.parse("2026-07-06T00:00:00Z"), outbox.getProcessedAt());
    ArgumentCaptor<PaymentDomainEventPayload> captor =
        ArgumentCaptor.forClass(PaymentDomainEventPayload.class);
    verify(eventHandler).handle(captor.capture());
    assertEquals("payment.succeeded.v1", captor.getValue().eventType());
    assertEquals("pay_1", captor.getValue().paymentRequestId());
  }

  @Test
  void processOne_shouldMarkFailedAndScheduleRetryWhenHandlerFails() throws Exception {
    PaymentDomainEventOutbox outbox = outbox(payload(PaymentDomainEventType.PAYMENT_SUCCEEDED));
    when(outboxRepository.findByIdForUpdate(100L)).thenReturn(Optional.of(outbox));
    doThrow(new IllegalStateException("ticket service down"))
        .when(eventHandler)
        .handle(any(PaymentDomainEventPayload.class));

    boolean processed = processor.processOne(100L);

    assertFalse(processed);
    assertEquals(PaymentDomainEventStatus.FAILED, outbox.getStatus());
    assertEquals(1, outbox.getAttemptCount());
    assertEquals("ticket service down", outbox.getLastError());
    assertEquals(OffsetDateTime.parse("2026-07-06T00:00:30Z"), outbox.getNextRetryAt());
  }

  @Test
  void processOne_shouldMoveToDeadLetterWhenMaxRetryExceeded() throws Exception {
    properties.setMaxRetryCount(1);
    PaymentDomainEventOutbox outbox = outbox(payload(PaymentDomainEventType.PAYMENT_SUCCEEDED));
    when(outboxRepository.findByIdForUpdate(100L)).thenReturn(Optional.of(outbox));
    doThrow(new IllegalStateException("permanent failure"))
        .when(eventHandler)
        .handle(any(PaymentDomainEventPayload.class));

    processor.processOne(100L);

    assertEquals(PaymentDomainEventStatus.DEAD_LETTER, outbox.getStatus());
    assertEquals(1, outbox.getAttemptCount());
    assertEquals(null, outbox.getNextRetryAt());
  }

  private PaymentDomainEventOutbox outbox(PaymentDomainEventPayload payload) throws Exception {
    return new PaymentDomainEventOutbox(
        payload.eventId(),
        payload.eventType(),
        payload.eventVersion(),
        payload.paymentRequestId(),
        payload.dedupeKey(),
        objectMapper.writeValueAsString(payload),
        OffsetDateTime.parse("2026-07-06T00:00:00Z"));
  }

  private PaymentDomainEventPayload payload(PaymentDomainEventType type) {
    return new PaymentDomainEventPayload(
        "event_1",
        type.eventType(),
        type.version(),
        OffsetDateTime.parse("2026-07-06T00:00:00Z"),
        1L,
        "pay_1",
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
        "payment:pay_1:succeeded:v1",
        "trace_1");
  }
}

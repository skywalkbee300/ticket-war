package com.ticketwar.backend.notification.outbox.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ticketwar.backend.notification.config.NotificationRequestOutboxProperties;
import com.ticketwar.backend.notification.entity.NotificationType;
import com.ticketwar.backend.notification.outbox.dto.NotificationRequestPayload;
import com.ticketwar.backend.notification.outbox.entity.NotificationRequestOutbox;
import com.ticketwar.backend.notification.outbox.entity.NotificationRequestStatus;
import com.ticketwar.backend.notification.outbox.repository.NotificationRequestOutboxRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.slf4j.MDC;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

@ExtendWith(MockitoExtension.class)
class NotificationRequestOutboxServiceTest {

  @Mock private NotificationRequestOutboxRepository outboxRepository;
  @Mock private NotificationRequestOutboxItemProcessor itemProcessor;

  private NotificationRequestOutboxService service;
  private NotificationRequestOutboxProperties properties;
  private Clock clock;

  @BeforeEach
  void setUp() {
    clock = Clock.fixed(Instant.parse("2026-07-01T00:00:00Z"), ZoneOffset.UTC);
    properties = new NotificationRequestOutboxProperties();
    service =
        new NotificationRequestOutboxService(outboxRepository, itemProcessor, properties, clock);
  }

  @Test
  void enqueue_shouldPersistOutboxAndProcessAfterCommit() {
    NotificationRequestPayload payload = payload("PAYMENT_SUCCESS:pay_1");
    when(outboxRepository.existsByDedupeKey("PAYMENT_SUCCESS:pay_1")).thenReturn(false);
    when(outboxRepository.save(any(NotificationRequestOutbox.class)))
        .thenAnswer(
            invocation -> {
              NotificationRequestOutbox outbox = invocation.getArgument(0);
              ReflectionTestUtils.setField(outbox, "id", 900L);
              return outbox;
            });

    TransactionSynchronizationManager.initSynchronization();
    MDC.put("traceId", "trace-1");
    try {
      service.enqueue("PAYMENT", "pay_1", payload);

      verify(itemProcessor, never()).processOne(900L);
      TransactionSynchronizationManager.getSynchronizations().stream()
          .forEach(TransactionSynchronization::afterCommit);
      verify(itemProcessor).processOne(900L);
    } finally {
      MDC.clear();
      TransactionSynchronizationManager.clearSynchronization();
    }

    ArgumentCaptor<NotificationRequestOutbox> captor =
        ArgumentCaptor.forClass(NotificationRequestOutbox.class);
    verify(outboxRepository).save(captor.capture());
    NotificationRequestOutbox outbox = captor.getValue();
    assertEquals("notification.send.requested.v1", outbox.getEventType());
    assertEquals(1, outbox.getEventVersion());
    assertEquals("PAYMENT", outbox.getSourceType());
    assertEquals("pay_1", outbox.getSourceId());
    assertEquals("PAYMENT_SUCCESS:pay_1", outbox.getDedupeKey());
    assertEquals("trace-1", outbox.getTraceId());
    assertEquals(NotificationRequestStatus.PENDING, outbox.getStatus());
    assertEquals(OffsetDateTime.parse("2026-07-01T00:00:00Z"), outbox.getCreatedAt());
    assertTrue(outbox.getPayloadJson().contains("\"userId\":10"));
    assertTrue(outbox.getPayloadJson().contains("\"recipientContactUpdatedAt\""));
  }

  @Test
  void enqueue_shouldSkipDuplicateDedupeKey() {
    NotificationRequestPayload payload = payload("PAYMENT_SUCCESS:pay_1");
    when(outboxRepository.existsByDedupeKey("PAYMENT_SUCCESS:pay_1")).thenReturn(true);

    service.enqueue("PAYMENT", "pay_1", payload);

    verify(outboxRepository, never()).save(any(NotificationRequestOutbox.class));
    verify(itemProcessor, never()).processOne(any());
  }

  @Test
  void enqueue_shouldProcessImmediatelyWhenSynchronizationIsNotActive() {
    NotificationRequestPayload payload = payload("PAYMENT_SUCCESS:pay_1");
    when(outboxRepository.existsByDedupeKey("PAYMENT_SUCCESS:pay_1")).thenReturn(false);
    when(outboxRepository.save(any(NotificationRequestOutbox.class)))
        .thenAnswer(
            invocation -> {
              NotificationRequestOutbox outbox = invocation.getArgument(0);
              ReflectionTestUtils.setField(outbox, "id", 901L);
              return outbox;
            });

    service.enqueue("PAYMENT", "pay_1", payload);

    verify(itemProcessor).processOne(901L);
  }

  @Test
  void enqueue_shouldOnlyPersistOutboxWhenLocalProcessingDisabled() {
    properties.setLocalProcessingEnabled(false);
    NotificationRequestPayload payload = payload("PAYMENT_SUCCESS:pay_1");
    when(outboxRepository.existsByDedupeKey("PAYMENT_SUCCESS:pay_1")).thenReturn(false);
    when(outboxRepository.save(any(NotificationRequestOutbox.class)))
        .thenAnswer(
            invocation -> {
              NotificationRequestOutbox outbox = invocation.getArgument(0);
              ReflectionTestUtils.setField(outbox, "id", 902L);
              return outbox;
            });

    service.enqueue("PAYMENT", "pay_1", payload);

    verify(outboxRepository).save(any(NotificationRequestOutbox.class));
    verify(itemProcessor, never()).processOne(any());
  }

  private NotificationRequestPayload payload(String dedupeKey) {
    return new NotificationRequestPayload(
            10L,
            NotificationType.PAYMENT_SUCCESS,
            "결제가 완료되었습니다",
            "결제가 완료되었습니다.",
            "PAYMENT",
            "pay_1",
            dedupeKey)
        .withRecipientContact(
            "fan@example.com", "010-0000-0000", OffsetDateTime.parse("2026-07-01T00:00:00Z"));
  }
}

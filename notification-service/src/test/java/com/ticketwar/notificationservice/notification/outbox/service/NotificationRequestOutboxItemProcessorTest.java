package com.ticketwar.notificationservice.notification.outbox.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ticketwar.notificationservice.config.NotificationRequestOutboxProperties;
import com.ticketwar.notificationservice.notification.entity.NotificationType;
import com.ticketwar.notificationservice.notification.outbox.dto.NotificationRequestPayload;
import com.ticketwar.notificationservice.notification.outbox.entity.NotificationRequestOutbox;
import com.ticketwar.notificationservice.notification.outbox.entity.NotificationRequestStatus;
import com.ticketwar.notificationservice.notification.outbox.repository.NotificationRequestOutboxRepository;
import com.ticketwar.notificationservice.notification.service.UserNotificationService;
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
import org.slf4j.MDC;

@ExtendWith(MockitoExtension.class)
class NotificationRequestOutboxItemProcessorTest {

  @Mock private NotificationRequestOutboxRepository outboxRepository;
  @Mock private UserNotificationService userNotificationService;

  private NotificationRequestOutboxItemProcessor processor;
  private NotificationRequestOutboxProperties properties;
  private ObjectMapper objectMapper;

  @BeforeEach
  void setUp() {
    properties = new NotificationRequestOutboxProperties();
    properties.setMaxRetryCount(2);
    properties.setRetryDelaySeconds(30);
    objectMapper = new ObjectMapper();
    Clock clock = Clock.fixed(Instant.parse("2026-07-01T00:00:00Z"), ZoneOffset.UTC);
    processor =
        new NotificationRequestOutboxItemProcessor(
            outboxRepository, userNotificationService, properties, objectMapper, clock);
  }

  @Test
  void processOne_shouldCreateNotificationAndMarkProcessedWithTrace() throws Exception {
    NotificationRequestOutbox outbox = outbox(payload("PAYMENT_SUCCESS:pay_1"));
    when(outboxRepository.findByIdForUpdate(100L)).thenReturn(Optional.of(outbox));

    boolean processed = processor.processOne(100L);

    assertTrue(processed);
    assertEquals(NotificationRequestStatus.PROCESSED, outbox.getStatus());
    assertEquals(OffsetDateTime.parse("2026-07-01T00:00:00Z"), outbox.getProcessedAt());
    assertNull(MDC.get("traceId"));
    ArgumentCaptor<NotificationRequestPayload> captor =
        ArgumentCaptor.forClass(NotificationRequestPayload.class);
    verify(userNotificationService).createRequestedNotification(captor.capture());
    assertEquals(10L, captor.getValue().userId());
    assertEquals(NotificationType.PAYMENT_SUCCESS, captor.getValue().type());
  }

  @Test
  void processOne_shouldMarkFailedAndScheduleRetryWhenDeliveryFails() throws Exception {
    NotificationRequestOutbox outbox = outbox(payload("PAYMENT_SUCCESS:pay_1"));
    when(outboxRepository.findByIdForUpdate(100L)).thenReturn(Optional.of(outbox));
    doThrow(new IllegalStateException("mail provider down"))
        .when(userNotificationService)
        .createRequestedNotification(any(NotificationRequestPayload.class));

    boolean processed = processor.processOne(100L);

    assertFalse(processed);
    assertEquals(NotificationRequestStatus.FAILED, outbox.getStatus());
    assertEquals(1, outbox.getAttemptCount());
    assertEquals("mail provider down", outbox.getLastError());
    assertEquals(OffsetDateTime.parse("2026-07-01T00:00:30Z"), outbox.getNextRetryAt());
  }

  @Test
  void processOne_shouldMoveToDeadLetterWhenMaxRetryExceeded() throws Exception {
    properties.setMaxRetryCount(1);
    NotificationRequestOutbox outbox = outbox(payload("PAYMENT_SUCCESS:pay_1"));
    when(outboxRepository.findByIdForUpdate(100L)).thenReturn(Optional.of(outbox));
    doThrow(new IllegalStateException("permanent failure"))
        .when(userNotificationService)
        .createRequestedNotification(any(NotificationRequestPayload.class));

    processor.processOne(100L);

    assertEquals(NotificationRequestStatus.DEAD_LETTER, outbox.getStatus());
    assertEquals(1, outbox.getAttemptCount());
    assertNull(outbox.getNextRetryAt());
  }

  @Test
  void processOne_shouldRetryStaleProcessingOutbox() throws Exception {
    properties.setProcessingTimeoutSeconds(60);
    NotificationRequestOutbox outbox = outbox(payload("PAYMENT_SUCCESS:pay_1"));
    outbox.markProcessing(OffsetDateTime.parse("2026-06-30T23:58:00Z"));
    when(outboxRepository.findByIdForUpdate(100L)).thenReturn(Optional.of(outbox));

    boolean processed = processor.processOne(100L);

    assertTrue(processed);
    assertEquals(NotificationRequestStatus.PROCESSED, outbox.getStatus());
    verify(userNotificationService)
        .createRequestedNotification(any(NotificationRequestPayload.class));
  }

  @Test
  void processOne_shouldSkipFreshProcessingOutbox() throws Exception {
    properties.setProcessingTimeoutSeconds(300);
    NotificationRequestOutbox outbox = outbox(payload("PAYMENT_SUCCESS:pay_1"));
    outbox.markProcessing(OffsetDateTime.parse("2026-06-30T23:59:30Z"));
    when(outboxRepository.findByIdForUpdate(100L)).thenReturn(Optional.of(outbox));

    boolean processed = processor.processOne(100L);

    assertFalse(processed);
    assertEquals(NotificationRequestStatus.PROCESSING, outbox.getStatus());
  }

  private NotificationRequestOutbox outbox(NotificationRequestPayload payload) throws Exception {
    return new NotificationRequestOutbox(
        "PAYMENT",
        "pay_1",
        payload.dedupeKey(),
        "trace-1",
        objectMapper.writeValueAsString(payload),
        OffsetDateTime.parse("2026-07-01T00:00:00Z"));
  }

  private NotificationRequestPayload payload(String dedupeKey) {
    return new NotificationRequestPayload(
        10L,
        NotificationType.PAYMENT_SUCCESS,
        "결제가 완료되었습니다",
        "결제가 완료되었습니다.",
        "PAYMENT",
        "pay_1",
        dedupeKey);
  }
}

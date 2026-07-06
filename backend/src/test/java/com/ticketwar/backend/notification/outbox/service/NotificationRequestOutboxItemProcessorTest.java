package com.ticketwar.backend.notification.outbox.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ticketwar.backend.notification.config.NotificationRequestOutboxProperties;
import com.ticketwar.backend.notification.entity.NotificationType;
import com.ticketwar.backend.notification.outbox.dto.NotificationRequestPayload;
import com.ticketwar.backend.notification.outbox.entity.NotificationRequestOutbox;
import com.ticketwar.backend.notification.outbox.entity.NotificationRequestStatus;
import com.ticketwar.backend.notification.outbox.repository.NotificationRequestOutboxRepository;
import com.ticketwar.backend.notification.service.UserNotificationService;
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
class NotificationRequestOutboxItemProcessorTest {

  @Mock private NotificationRequestOutboxRepository outboxRepository;
  @Mock private UserNotificationService userNotificationService;

  private NotificationRequestOutboxItemProcessor processor;
  private NotificationRequestOutboxProperties properties;
  private ObjectMapper objectMapper;
  private Clock clock;

  @BeforeEach
  void setUp() {
    properties = new NotificationRequestOutboxProperties();
    properties.setMaxRetryCount(2);
    properties.setRetryDelaySeconds(30);
    objectMapper = new ObjectMapper();
    clock = Clock.fixed(Instant.parse("2026-07-01T00:00:00Z"), ZoneOffset.UTC);
    processor =
        new NotificationRequestOutboxItemProcessor(
            outboxRepository, userNotificationService, properties, clock);
  }

  @Test
  void processOne_shouldCreateNotificationAndMarkProcessed() throws Exception {
    NotificationRequestOutbox outbox = outbox(payload("PAYMENT_SUCCESS:pay_1"));
    when(outboxRepository.findByIdForUpdate(100L)).thenReturn(Optional.of(outbox));

    boolean processed = processor.processOne(100L);

    assertTrue(processed);
    assertEquals(NotificationRequestStatus.PROCESSED, outbox.getStatus());
    assertEquals(OffsetDateTime.parse("2026-07-01T00:00:00Z"), outbox.getProcessedAt());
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

    assertEquals(false, processed);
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
    assertEquals(null, outbox.getNextRetryAt());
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

package com.ticketwar.notificationservice.msa.kafka;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ticketwar.notificationservice.notification.outbox.dto.NotificationRequestPayload;
import com.ticketwar.notificationservice.notification.service.UserNotificationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class KafkaNotificationEventConsumerTest {

  @Mock private KafkaConsumerInboxStore inboxStore;
  @Mock private KafkaFailedEventStore failedEventStore;
  @Mock private KafkaEventMetrics metrics;
  @Mock private UserNotificationService userNotificationService;

  private KafkaNotificationEventConsumer consumer;

  @BeforeEach
  void setUp() {
    consumer =
        new KafkaNotificationEventConsumer(
            new ObjectMapper(), inboxStore, failedEventStore, metrics, userNotificationService);
  }

  @Test
  void consume_shouldResolveFailureAfterSuccessfulProjection() throws Exception {
    when(inboxStore.start(any(KafkaDomainEventEnvelope.class), eq("notification-service")))
        .thenReturn(true);

    boolean processed = consumer.consume(paymentSucceededMessage());

    assertThat(processed).isTrue();
    verify(userNotificationService)
        .createRequestedNotification(any(NotificationRequestPayload.class));
    verify(failedEventStore).resolveByEventId("pay-evt-1");
  }

  @Test
  void consume_shouldTreatAlreadyProcessedInboxAsResolved() throws Exception {
    when(inboxStore.start(any(KafkaDomainEventEnvelope.class), eq("notification-service")))
        .thenReturn(false);
    when(inboxStore.isProcessed("pay-evt-1", "notification-service")).thenReturn(true);

    boolean processed = consumer.consume(paymentSucceededMessage());

    assertThat(processed).isTrue();
    verify(failedEventStore).resolveByEventId("pay-evt-1");
  }

  @Test
  void consume_shouldCreateGiftRequestedNotificationForRecipient() throws Exception {
    when(inboxStore.start(any(KafkaDomainEventEnvelope.class), eq("notification-service")))
        .thenReturn(true);

    boolean processed = consumer.consume(ticketGiftRequestedMessage());

    assertThat(processed).isTrue();
    verify(userNotificationService)
        .createRequestedNotification(
            org.mockito.ArgumentMatchers.argThat(
                payload ->
                    payload.userId().equals(31L)
                        && payload.type()
                            == com.ticketwar.notificationservice.notification.entity
                                .NotificationType.TICKET_GIFT_REQUESTED));
  }

  @Test
  void consume_shouldRecordMalformedMessageForOperations() {
    when(failedEventStore.recordUnparseableFailure(eq("not-json"), contains("Unrecognized token")))
        .thenReturn(true);

    assertThatThrownBy(() -> consumer.consume("not-json"))
        .isInstanceOf(com.fasterxml.jackson.core.JsonProcessingException.class);

    verify(metrics).recordConsumerFailed("notification-service", "invalid.kafka.message.v1");
    verify(metrics).recordConsumerFailedEvent("notification-service", "invalid.kafka.message.v1");
  }

  private String paymentSucceededMessage() {
    return """
        {
          "eventId": "pay-evt-1",
          "eventType": "payment.succeeded.v1",
          "eventVersion": 1,
          "aggregateType": "PAYMENT",
          "aggregateId": "pay_1",
          "payload": {
            "userId": 10
          }
        }
        """;
  }

  private String ticketGiftRequestedMessage() {
    return """
        {
          "eventId": "gift-evt-1",
          "eventType": "ticket.gift.requested.v1",
          "eventVersion": 1,
          "aggregateType": "TICKET",
          "aggregateId": "TW-1",
          "payload": {
            "userId": 31,
            "senderUserId": 30,
            "recipientUserId": 31
          }
        }
        """;
  }
}

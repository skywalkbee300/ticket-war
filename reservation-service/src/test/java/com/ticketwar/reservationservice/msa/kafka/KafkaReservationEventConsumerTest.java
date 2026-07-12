package com.ticketwar.reservationservice.msa.kafka;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ticketwar.reservationservice.reservation.dto.ReservationPaymentEventRequestDto;
import com.ticketwar.reservationservice.reservation.service.ReservationOperationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class KafkaReservationEventConsumerTest {

  @Mock private KafkaConsumerInboxStore inboxStore;
  @Mock private KafkaFailedEventStore failedEventStore;
  @Mock private KafkaEventMetrics metrics;
  @Mock private ReservationOperationService reservationOperationService;

  private KafkaReservationEventConsumer consumer;

  @BeforeEach
  void setUp() {
    consumer =
        new KafkaReservationEventConsumer(
            new ObjectMapper(), inboxStore, failedEventStore, metrics, reservationOperationService);
  }

  @Test
  void consume_shouldHandlePaymentEventAndMarkProcessed() throws Exception {
    String message =
        """
        {
          "eventId": "pay-evt-1",
          "eventType": "payment.succeeded.v1",
          "eventVersion": 1,
          "traceId": "trace-1",
            "payload": {
              "paymentRequestId": "pay_1",
              "paymentId": 20,
              "reservationId": 10,
              "reason": "approved"
          }
        }
        """;
    when(inboxStore.start(
            org.mockito.ArgumentMatchers.any(KafkaDomainEventEnvelope.class),
            eq("reservation-service")))
        .thenReturn(true);

    consumer.consume(message);

    ArgumentCaptor<ReservationPaymentEventRequestDto> captor =
        ArgumentCaptor.forClass(ReservationPaymentEventRequestDto.class);
    verify(reservationOperationService).handlePaymentEvent(captor.capture(), eq("trace-1"));
    assertThatRequestMatches(captor.getValue());
    verify(inboxStore)
        .markProcessed(
            org.mockito.ArgumentMatchers.any(KafkaDomainEventEnvelope.class),
            eq("reservation-service"));
    verify(failedEventStore).resolveByEventId("pay-evt-1");
  }

  @Test
  void consume_shouldSkipDuplicateInboxEvent() throws Exception {
    when(inboxStore.start(
            org.mockito.ArgumentMatchers.any(KafkaDomainEventEnvelope.class),
            eq("reservation-service")))
        .thenReturn(false);

    consumer.consume(paymentEventMessage());

    verify(reservationOperationService, never())
        .handlePaymentEvent(
            org.mockito.ArgumentMatchers.any(ReservationPaymentEventRequestDto.class),
            org.mockito.ArgumentMatchers.any());
  }

  @Test
  void consume_shouldResolveFailedEventWhenInboxWasAlreadyProcessed() throws Exception {
    when(inboxStore.start(
            org.mockito.ArgumentMatchers.any(KafkaDomainEventEnvelope.class),
            eq("reservation-service")))
        .thenReturn(false);
    when(inboxStore.isProcessed("pay-evt-1", "reservation-service")).thenReturn(true);

    boolean processed = consumer.consume(paymentEventMessage());

    org.assertj.core.api.Assertions.assertThat(processed).isTrue();
    verify(failedEventStore).resolveByEventId("pay-evt-1");
  }

  @Test
  void consume_shouldMarkFailedWhenOperationFails() {
    when(inboxStore.start(
            org.mockito.ArgumentMatchers.any(KafkaDomainEventEnvelope.class),
            eq("reservation-service")))
        .thenReturn(true);
    org.mockito.Mockito.doThrow(new IllegalStateException("boom"))
        .when(reservationOperationService)
        .handlePaymentEvent(
            org.mockito.ArgumentMatchers.any(ReservationPaymentEventRequestDto.class),
            eq("trace-1"));
    when(failedEventStore.recordFailure(
            org.mockito.ArgumentMatchers.any(KafkaDomainEventEnvelope.class),
            org.mockito.ArgumentMatchers.anyString(),
            eq("boom")))
        .thenReturn(true);

    assertThatThrownBy(() -> consumer.consume(paymentEventMessage()))
        .isInstanceOf(IllegalStateException.class);

    verify(inboxStore)
        .markFailed(
            org.mockito.ArgumentMatchers.any(KafkaDomainEventEnvelope.class),
            eq("reservation-service"),
            eq("boom"));
    verify(failedEventStore)
        .recordFailure(
            org.mockito.ArgumentMatchers.any(KafkaDomainEventEnvelope.class),
            org.mockito.ArgumentMatchers.anyString(),
            eq("boom"));
    verify(metrics).recordConsumerFailedEvent("reservation-service", "payment.succeeded.v1");
  }

  @Test
  void consume_shouldRecordMalformedMessageForOperations() {
    when(failedEventStore.recordUnparseableFailure(
            eq("not-json"), org.mockito.ArgumentMatchers.contains("Unrecognized token")))
        .thenReturn(true);

    assertThatThrownBy(() -> consumer.consume("not-json"))
        .isInstanceOf(com.fasterxml.jackson.core.JsonProcessingException.class);

    verify(failedEventStore)
        .recordUnparseableFailure(
            eq("not-json"), org.mockito.ArgumentMatchers.contains("Unrecognized token"));
    verify(metrics).recordConsumerFailed("reservation-service", "invalid.kafka.message.v1");
    verify(metrics).recordConsumerFailedEvent("reservation-service", "invalid.kafka.message.v1");
  }

  private String paymentEventMessage() {
    return """
        {
          "eventId": "pay-evt-1",
          "eventType": "payment.succeeded.v1",
          "eventVersion": 1,
          "traceId": "trace-1",
            "payload": {
              "paymentRequestId": "pay_1",
              "paymentId": 20,
              "reservationId": 10
          }
        }
        """;
  }

  private void assertThatRequestMatches(ReservationPaymentEventRequestDto request) {
    org.assertj.core.api.Assertions.assertThat(request.eventId()).isEqualTo("pay-evt-1");
    org.assertj.core.api.Assertions.assertThat(request.eventType())
        .isEqualTo("payment.succeeded.v1");
    org.assertj.core.api.Assertions.assertThat(request.paymentRequestId()).isEqualTo("pay_1");
    org.assertj.core.api.Assertions.assertThat(request.paymentId()).isEqualTo(20L);
    org.assertj.core.api.Assertions.assertThat(request.reservationId()).isEqualTo(10L);
    org.assertj.core.api.Assertions.assertThat(request.reason()).isEqualTo("approved");
  }
}

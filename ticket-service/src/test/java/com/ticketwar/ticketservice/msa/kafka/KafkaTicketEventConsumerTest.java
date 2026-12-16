package com.ticketwar.ticketservice.msa.kafka;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ticketwar.ticketservice.ticket.dto.TicketIssueRequestDto;
import com.ticketwar.ticketservice.ticket.dto.TicketOperationRequestDto;
import com.ticketwar.ticketservice.ticket.service.TicketOperationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class KafkaTicketEventConsumerTest {

  @Mock private KafkaConsumerInboxStore inboxStore;
  @Mock private KafkaFailedEventStore failedEventStore;
  @Mock private KafkaEventMetrics metrics;
  @Mock private TicketOperationService ticketOperationService;

  private KafkaTicketEventConsumer consumer;

  @BeforeEach
  void setUp() {
    consumer =
        new KafkaTicketEventConsumer(
            new ObjectMapper(), inboxStore, failedEventStore, metrics, ticketOperationService);
  }

  @Test
  void consume_shouldIssueTicketWhenReservationConfirmed() throws Exception {
    when(inboxStore.start(
            org.mockito.ArgumentMatchers.any(KafkaDomainEventEnvelope.class), eq("ticket-service")))
        .thenReturn(true);

    consumer.consume(reservationConfirmedMessage());

    ArgumentCaptor<TicketIssueRequestDto> captor =
        ArgumentCaptor.forClass(TicketIssueRequestDto.class);
    verify(ticketOperationService).issue(captor.capture(), eq("trace-1"));
    TicketIssueRequestDto request = captor.getValue();
    org.assertj.core.api.Assertions.assertThat(request.eventId()).isEqualTo("res-evt-0");
    org.assertj.core.api.Assertions.assertThat(request.paymentRequestId()).isEqualTo("pay_1");
    org.assertj.core.api.Assertions.assertThat(request.reservationId()).isEqualTo(10L);
    org.assertj.core.api.Assertions.assertThat(request.paymentId()).isEqualTo(20L);
    org.assertj.core.api.Assertions.assertThat(request.userId()).isEqualTo(30L);
    org.assertj.core.api.Assertions.assertThat(request.gameId()).isEqualTo(40L);
    org.assertj.core.api.Assertions.assertThat(request.seatId()).isEqualTo(50L);
    org.assertj.core.api.Assertions.assertThat(request.reservationStatus()).isEqualTo("CONFIRMED");
    org.assertj.core.api.Assertions.assertThat(request.paymentStatus()).isEqualTo("SUCCESS");
    verify(inboxStore)
        .markProcessed(
            org.mockito.ArgumentMatchers.any(KafkaDomainEventEnvelope.class), eq("ticket-service"));
    verify(failedEventStore).resolveByEventId("res-evt-0");
  }

  @Test
  void confirmedEventCarriesDisplayAndDiscountSnapshotsToIssuance() throws Exception {
    when(inboxStore.start(org.mockito.ArgumentMatchers.any(), eq("ticket-service")))
        .thenReturn(true);
    var mapper = new ObjectMapper();
    var event =
        (com.fasterxml.jackson.databind.node.ObjectNode)
            mapper.readTree(reservationConfirmedMessage());
    var payload = (com.fasterxml.jackson.databind.node.ObjectNode) event.get("payload");
    payload
        .put("homeTeam", "LG")
        .put("awayTeam", "DOOSAN")
        .put("stadiumName", "Jamsil")
        .put("startsAt", "2026-12-04T18:30:00+09:00")
        .put("section", "101")
        .put("rowLabel", "A")
        .put("seatNumber", 8)
        .put("ticketType", "ADULT")
        .put("priceSnapshot", 11000)
        .put("basePriceSnapshot", 12000)
        .put("discountAmountSnapshot", 1000)
        .put("promotionCode", "WELCOME")
        .put("promotionDiscountAmount", 1000)
        .put("paymentAmount", 11000);
    consumer.consume(mapper.writeValueAsString(event));
    var captor = ArgumentCaptor.forClass(TicketIssueRequestDto.class);
    verify(ticketOperationService).issue(captor.capture(), eq("trace-1"));
    var issued = captor.getValue();
    org.assertj.core.api.Assertions.assertThat(issued.homeTeam()).isEqualTo("LG");
    org.assertj.core.api.Assertions.assertThat(issued.awayTeam()).isEqualTo("DOOSAN");
    org.assertj.core.api.Assertions.assertThat(issued.seatNumber()).isEqualTo(8);
    org.assertj.core.api.Assertions.assertThat(issued.priceSnapshot()).isEqualTo(11000);
    org.assertj.core.api.Assertions.assertThat(issued.promotionCode()).isEqualTo("WELCOME");
    org.assertj.core.api.Assertions.assertThat(issued.startsAt())
        .isEqualTo(java.time.OffsetDateTime.parse("2026-12-04T18:30:00+09:00"));
  }

  @Test
  void consume_shouldCancelTicketWhenReservationCancelled() throws Exception {
    when(inboxStore.start(
            org.mockito.ArgumentMatchers.any(KafkaDomainEventEnvelope.class), eq("ticket-service")))
        .thenReturn(true);

    consumer.consume(reservationCancelledMessage());

    ArgumentCaptor<TicketOperationRequestDto> captor =
        ArgumentCaptor.forClass(TicketOperationRequestDto.class);
    verify(ticketOperationService).cancelByReservationId(eq(10L), captor.capture(), eq(null));
    org.assertj.core.api.Assertions.assertThat(captor.getValue().eventId()).isEqualTo("res-evt-1");
    org.assertj.core.api.Assertions.assertThat(captor.getValue().reason()).isEqualTo("cancelled");
  }

  @Test
  void consume_shouldCancelTicketByPaymentRequestWhenPaymentEventContainsRequestId()
      throws Exception {
    when(inboxStore.start(
            org.mockito.ArgumentMatchers.any(KafkaDomainEventEnvelope.class), eq("ticket-service")))
        .thenReturn(true);

    consumer.consume(paymentRefundCompletedMessage());

    ArgumentCaptor<TicketOperationRequestDto> captor =
        ArgumentCaptor.forClass(TicketOperationRequestDto.class);
    verify(ticketOperationService)
        .cancelByPaymentRequestId(eq("pay_1"), captor.capture(), eq("trace-2"));
    org.assertj.core.api.Assertions.assertThat(captor.getValue().eventId()).isEqualTo("pay-evt-1");
    org.assertj.core.api.Assertions.assertThat(captor.getValue().reason()).isEqualTo("refunded");
  }

  @Test
  void consume_shouldSkipDuplicateInboxEvent() throws Exception {
    when(inboxStore.start(
            org.mockito.ArgumentMatchers.any(KafkaDomainEventEnvelope.class), eq("ticket-service")))
        .thenReturn(false);

    consumer.consume(reservationConfirmedMessage());

    verify(ticketOperationService, never())
        .issue(
            org.mockito.ArgumentMatchers.any(TicketIssueRequestDto.class),
            org.mockito.ArgumentMatchers.any());
  }

  @Test
  void consume_shouldResolveFailedEventWhenInboxWasAlreadyProcessed() throws Exception {
    when(inboxStore.start(
            org.mockito.ArgumentMatchers.any(KafkaDomainEventEnvelope.class), eq("ticket-service")))
        .thenReturn(false);
    when(inboxStore.isProcessed("res-evt-0", "ticket-service")).thenReturn(true);

    boolean processed = consumer.consume(reservationConfirmedMessage());

    org.assertj.core.api.Assertions.assertThat(processed).isTrue();
    verify(failedEventStore).resolveByEventId("res-evt-0");
  }

  @Test
  void consume_shouldMarkFailedWhenOperationFails() {
    when(inboxStore.start(
            org.mockito.ArgumentMatchers.any(KafkaDomainEventEnvelope.class), eq("ticket-service")))
        .thenReturn(true);
    org.mockito.Mockito.doThrow(new IllegalStateException("boom"))
        .when(ticketOperationService)
        .issue(org.mockito.ArgumentMatchers.any(TicketIssueRequestDto.class), eq("trace-1"));
    when(failedEventStore.recordFailure(
            org.mockito.ArgumentMatchers.any(KafkaDomainEventEnvelope.class),
            org.mockito.ArgumentMatchers.anyString(),
            eq("boom")))
        .thenReturn(true);

    assertThatThrownBy(() -> consumer.consume(reservationConfirmedMessage()))
        .isInstanceOf(IllegalStateException.class);

    verify(inboxStore)
        .markFailed(
            org.mockito.ArgumentMatchers.any(KafkaDomainEventEnvelope.class),
            eq("ticket-service"),
            eq("boom"));
    verify(failedEventStore)
        .recordFailure(
            org.mockito.ArgumentMatchers.any(KafkaDomainEventEnvelope.class),
            org.mockito.ArgumentMatchers.anyString(),
            eq("boom"));
    verify(metrics).recordConsumerFailedEvent("ticket-service", "reservation.confirmed.v1");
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
    verify(metrics).recordConsumerFailed("ticket-service", "invalid.kafka.message.v1");
    verify(metrics).recordConsumerFailedEvent("ticket-service", "invalid.kafka.message.v1");
  }

  private String reservationConfirmedMessage() {
    return """
        {
          "eventId": "res-evt-0",
          "eventType": "reservation.confirmed.v1",
          "eventVersion": 1,
          "traceId": "trace-1",
          "payload": {
            "sourcePaymentRequestId": "pay_1",
            "sourcePaymentId": 20,
            "reservationId": 10,
            "userId": 30,
            "gameId": 40,
            "seatId": 50,
            "bookingChannel": "ONLINE"
          }
        }
        """;
  }

  private String reservationCancelledMessage() {
    return """
        {
          "eventId": "res-evt-1",
          "eventType": "reservation.cancelled.v1",
          "eventVersion": 1,
          "payload": {
            "reservationId": 10,
            "reason": "cancelled"
          }
        }
        """;
  }

  private String paymentRefundCompletedMessage() {
    return """
        {
          "eventId": "pay-evt-1",
          "eventType": "payment.refund.completed.v1",
          "eventVersion": 1,
          "traceId": "trace-2",
          "payload": {
            "paymentRequestId": "pay_1",
            "reason": "refunded"
          }
        }
        """;
  }
}

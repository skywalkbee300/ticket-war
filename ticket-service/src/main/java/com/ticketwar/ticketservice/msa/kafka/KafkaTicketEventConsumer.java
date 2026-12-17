package com.ticketwar.ticketservice.msa.kafka;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ticketwar.ticketservice.ticket.dto.TicketIssueRequestDto;
import com.ticketwar.ticketservice.ticket.dto.TicketOperationRequestDto;
import com.ticketwar.ticketservice.ticket.service.TicketOperationService;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Service;

@Service
public class KafkaTicketEventConsumer {

  private static final String CONSUMER_NAME = "ticket-service";
  private static final String INVALID_EVENT_TYPE = "invalid.kafka.message.v1";
  private static final Logger log = LoggerFactory.getLogger(KafkaTicketEventConsumer.class);

  private final ObjectMapper objectMapper;
  private final KafkaConsumerInboxStore inboxStore;
  private final KafkaFailedEventStore failedEventStore;
  private final KafkaEventMetrics metrics;
  private final TicketOperationService ticketOperationService;

  public KafkaTicketEventConsumer(
      ObjectMapper objectMapper,
      KafkaConsumerInboxStore inboxStore,
      KafkaFailedEventStore failedEventStore,
      KafkaEventMetrics metrics,
      TicketOperationService ticketOperationService) {
    this.objectMapper = objectMapper;
    this.inboxStore = inboxStore;
    this.failedEventStore = failedEventStore;
    this.metrics = metrics;
    this.ticketOperationService = ticketOperationService;
  }

  @KafkaListener(
      topics = "#{'${app.msa.kafka.consumer.topics:}'.split(',')}",
      groupId = "${app.msa.kafka.consumer.group-id:ticket-service}",
      autoStartup = "${app.msa.kafka.consumer.enabled:false}")
  public boolean consume(String message) throws Exception {
    KafkaDomainEventEnvelope event = parse(message);
    Optional<TicketEventAction> action = toAction(event);
    if (action.isEmpty()) {
      log.debug(
          "Skip Kafka ticket consumer event: eventId={}, eventType={}",
          event.eventId(),
          event.eventType());
      return false;
    }
    if (!inboxStore.start(event, CONSUMER_NAME)) {
      metrics.recordConsumerDuplicate(CONSUMER_NAME, event.eventType());
      boolean processed = inboxStore.isProcessed(event.eventId(), CONSUMER_NAME);
      if (processed) {
        failedEventStore.resolveByEventId(event.eventId());
      }
      return processed;
    }

    try {
      action.get().apply(ticketOperationService, event);
      inboxStore.markProcessed(event, CONSUMER_NAME);
      failedEventStore.resolveByEventId(event.eventId());
      metrics.recordConsumerProcessed(CONSUMER_NAME, event.eventType());
      return true;
    } catch (Exception exception) {
      inboxStore.markFailed(event, CONSUMER_NAME, exception.getMessage());
      boolean firstFailure = failedEventStore.recordFailure(event, message, exception.getMessage());
      metrics.recordConsumerFailed(CONSUMER_NAME, event.eventType());
      if (firstFailure) {
        metrics.recordConsumerFailedEvent(CONSUMER_NAME, event.eventType());
      }
      throw exception;
    }
  }

  private KafkaDomainEventEnvelope parse(String message) throws Exception {
    try {
      KafkaDomainEventEnvelope event =
          objectMapper.readValue(message, KafkaDomainEventEnvelope.class);
      validate(event);
      return event;
    } catch (Exception exception) {
      boolean firstFailure =
          failedEventStore.recordUnparseableFailure(message, exception.getMessage());
      metrics.recordConsumerFailed(CONSUMER_NAME, INVALID_EVENT_TYPE);
      if (firstFailure) {
        metrics.recordConsumerFailedEvent(CONSUMER_NAME, INVALID_EVENT_TYPE);
      }
      throw exception;
    }
  }

  private Optional<TicketEventAction> toAction(KafkaDomainEventEnvelope event) {
    if ("reservation.confirmed.v1".equals(event.eventType())) {
      return Optional.of(this::issueTicket);
    }
    if ("payment.refund.completed.v1".equals(event.eventType())
        || "reservation.cancelled.v1".equals(event.eventType())
        || "reservation.expired.v1".equals(event.eventType())
        || "reservation.failed.v1".equals(event.eventType())) {
      return Optional.of(this::cancelTicket);
    }
    return Optional.empty();
  }

  private void issueTicket(
      TicketOperationService ticketOperationService, KafkaDomainEventEnvelope event) {
    ticketOperationService.issue(
        new TicketIssueRequestDto(
            event.eventId(),
            text(event, "sourcePaymentRequestId"),
            longValue(event, "reservationId"),
            longValue(event, "sourcePaymentId"),
            longValue(event, "userId"),
            longValue(event, "gameId"),
            longValue(event, "seatId"),
            "CONFIRMED",
            "SUCCESS",
            firstText(event, "deliveryMethod", "MOBILE_QR"),
            firstText(event, "bookingChannel", "ONLINE"),
            firstText(event, "bookingAudienceType", "GENERAL"),
            text(event, "stadiumName"),
            text(event, "homeTeam"),
            text(event, "awayTeam"),
            text(event, "startsAt") == null
                ? null
                : java.time.OffsetDateTime.parse(text(event, "startsAt")),
            text(event, "gameStatus"),
            text(event, "gameStatusReason"),
            text(event, "section"),
            text(event, "rowLabel"),
            integerValue(event, "seatNumber"),
            text(event, "ticketType"),
            integerValue(event, "priceSnapshot"),
            integerValue(event, "basePriceSnapshot"),
            integerValue(event, "discountAmountSnapshot"),
            text(event, "promotionCode"),
            integerValue(event, "promotionDiscountAmount"),
            integerValue(event, "paymentAmount"),
            text(event, "reason")),
        event.traceId());
  }

  private void cancelTicket(
      TicketOperationService ticketOperationService, KafkaDomainEventEnvelope event) {
    String paymentRequestId =
        firstText(event, "paymentRequestId", text(event, "sourcePaymentRequestId"));
    TicketOperationRequestDto request =
        new TicketOperationRequestDto(
            event.eventId(), firstText(event, "reason", "Kafka event cancellation"), null, null);
    if (paymentRequestId != null) {
      ticketOperationService.cancelByPaymentRequestId(paymentRequestId, request, event.traceId());
      return;
    }
    ticketOperationService.cancelByReservationId(
        longValue(event, "reservationId"), request, event.traceId());
  }

  private String firstText(KafkaDomainEventEnvelope event, String field, String fallback) {
    String value = text(event, field);
    return value == null ? fallback : value;
  }

  private String text(KafkaDomainEventEnvelope event, String field) {
    if (event.payload() == null || event.payload().get(field) == null) {
      return null;
    }
    String value = event.payload().get(field).asText(null);
    return value == null || value.isBlank() ? null : value.trim();
  }

  private Long longValue(KafkaDomainEventEnvelope event, String field) {
    if (event.payload() == null || event.payload().get(field) == null) {
      return null;
    }
    return event.payload().get(field).canConvertToLong()
        ? event.payload().get(field).asLong()
        : null;
  }

  private Integer integerValue(KafkaDomainEventEnvelope event, String field) {
    var value = event.payload() == null ? null : event.payload().get(field);
    return value != null && value.canConvertToInt() ? value.intValue() : null;
  }

  private void validate(KafkaDomainEventEnvelope event) {
    if (event == null || event.eventId() == null || event.eventId().isBlank()) {
      throw new IllegalArgumentException("Kafka domain event must contain eventId.");
    }
    if (event.eventType() == null || event.eventType().isBlank()) {
      throw new IllegalArgumentException("Kafka domain event must contain eventType.");
    }
  }

  @FunctionalInterface
  private interface TicketEventAction {
    void apply(TicketOperationService ticketOperationService, KafkaDomainEventEnvelope event);
  }
}

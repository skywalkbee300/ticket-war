package com.ticketwar.backend.payment.event.service;

import com.ticketwar.backend.integration.payment.PaymentNotificationPort;
import com.ticketwar.backend.integration.payment.PaymentResalePort;
import com.ticketwar.backend.integration.payment.PaymentSeatEventPort;
import com.ticketwar.backend.integration.payment.PaymentTicketPort;
import com.ticketwar.backend.integration.payment.ReservationPaymentPort;
import com.ticketwar.backend.msa.event.consumer.DomainEventConsumerInboxService;
import com.ticketwar.backend.payment.entity.Payment;
import com.ticketwar.backend.payment.entity.PaymentStatus;
import com.ticketwar.backend.payment.event.dto.PaymentDomainEventPayload;
import com.ticketwar.backend.payment.event.entity.PaymentDomainEventType;
import com.ticketwar.backend.payment.repository.PaymentRepository;
import com.ticketwar.backend.realtime.dto.SeatEventType;
import com.ticketwar.backend.realtime.dto.SeatStatusEvent;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import org.slf4j.MDC;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PaymentDomainEventHandler {

  private static final String CONSUMER_TICKET = "ticket";
  private static final String CONSUMER_RESERVATION = "reservation";
  private static final String CONSUMER_NOTIFICATION = "notification";
  private static final String CONSUMER_RESALE = "resale";

  private final PaymentRepository paymentRepository;
  private final ReservationPaymentPort reservationPort;
  private final PaymentTicketPort ticketPort;
  private final PaymentNotificationPort notificationPort;
  private final PaymentResalePort resalePort;
  private final PaymentSeatEventPort seatEventPort;
  private final DomainEventConsumerInboxService consumerInboxService;
  private final Clock clock;

  public PaymentDomainEventHandler(
      PaymentRepository paymentRepository,
      ReservationPaymentPort reservationPort,
      PaymentTicketPort ticketPort,
      PaymentNotificationPort notificationPort,
      PaymentResalePort resalePort,
      PaymentSeatEventPort seatEventPort,
      DomainEventConsumerInboxService consumerInboxService,
      Clock clock) {
    this.paymentRepository = paymentRepository;
    this.reservationPort = reservationPort;
    this.ticketPort = ticketPort;
    this.notificationPort = notificationPort;
    this.resalePort = resalePort;
    this.seatEventPort = seatEventPort;
    this.consumerInboxService = consumerInboxService;
    this.clock = clock;
  }

  @Transactional(noRollbackFor = RuntimeException.class)
  public void handle(PaymentDomainEventPayload payload) {
    if (payload == null || payload.paymentRequestId() == null || payload.eventType() == null) {
      return;
    }
    withTraceId(payload, () -> handleWithTrace(payload));
  }

  private void handleWithTrace(PaymentDomainEventPayload payload) {
    Payment payment =
        paymentRepository.findByPaymentRequestId(payload.paymentRequestId()).orElse(null);
    if (payment == null) {
      return;
    }

    PaymentDomainEventType eventType = PaymentDomainEventType.fromEventType(payload.eventType());
    switch (eventType) {
      case PAYMENT_SUCCEEDED -> handlePaymentSucceeded(payload, payment);
      case PAYMENT_FAILED -> handlePaymentFailed(payload, payment);
      case PAYMENT_REFUND_COMPLETED -> handlePaymentRefundCompleted(payment, payload);
    }
  }

  private void handlePaymentSucceeded(PaymentDomainEventPayload payload, Payment payment) {
    if (payment.getStatus() != PaymentStatus.SUCCESS) {
      return;
    }
    List<String> failedConsumers = new ArrayList<>();
    List<RuntimeException> failureCauses = new ArrayList<>();
    if (!processConsumer(
        payload,
        CONSUMER_RESERVATION,
        failedConsumers,
        failureCauses,
        () -> reservationPort.confirmForPaymentSuccess(payment))) {
      throwSagaFailure(payload, failedConsumers, failureCauses);
    }
    if (!processConsumer(
        payload,
        CONSUMER_TICKET,
        failedConsumers,
        failureCauses,
        () -> ticketPort.issueForPaymentSuccess(payment))) {
      throwSagaFailure(payload, failedConsumers, failureCauses);
    }
    processConsumer(
        payload,
        CONSUMER_NOTIFICATION,
        failedConsumers,
        failureCauses,
        () -> notificationPort.notifyPaymentSuccess(payment));
    throwSagaFailureIfNeeded(payload, failedConsumers, failureCauses);
  }

  private void handlePaymentFailed(PaymentDomainEventPayload payload, Payment payment) {
    if (payment.getStatus() == PaymentStatus.FAILED) {
      List<String> failedConsumers = new ArrayList<>();
      List<RuntimeException> failureCauses = new ArrayList<>();
      if (!processConsumer(
          payload,
          CONSUMER_RESERVATION,
          failedConsumers,
          failureCauses,
          () -> reservationPort.failForPaymentFailure(payment))) {
        throwSagaFailure(payload, failedConsumers, failureCauses);
      }
      processConsumer(
          payload,
          CONSUMER_NOTIFICATION,
          failedConsumers,
          failureCauses,
          () -> notificationPort.notifyPaymentFailed(payment, payload.reason()));
      throwSagaFailureIfNeeded(payload, failedConsumers, failureCauses);
      return;
    }
    if (payment.getStatus() == PaymentStatus.CANCELLED) {
      List<String> failedConsumers = new ArrayList<>();
      List<RuntimeException> failureCauses = new ArrayList<>();
      if (!processConsumer(
          payload,
          CONSUMER_RESERVATION,
          failedConsumers,
          failureCauses,
          () -> reservationPort.cancelForPaymentCancellation(payment))) {
        throwSagaFailure(payload, failedConsumers, failureCauses);
      }
      processConsumer(
          payload,
          CONSUMER_NOTIFICATION,
          failedConsumers,
          failureCauses,
          () -> notificationPort.notifyPaymentCancelled(payment, payload.reason()));
      throwSagaFailureIfNeeded(payload, failedConsumers, failureCauses);
    }
  }

  private void handlePaymentRefundCompleted(Payment payment, PaymentDomainEventPayload payload) {
    if (payment.getStatus() != PaymentStatus.CANCELLED) {
      return;
    }
    List<String> failedConsumers = new ArrayList<>();
    List<RuntimeException> failureCauses = new ArrayList<>();
    if (!processConsumer(
        payload,
        CONSUMER_RESERVATION,
        failedConsumers,
        failureCauses,
        () -> reservationPort.cancelForPaymentCancellation(payment))) {
      throwSagaFailure(payload, failedConsumers, failureCauses);
    }
    if (!processConsumer(
        payload,
        CONSUMER_TICKET,
        failedConsumers,
        failureCauses,
        () ->
            ticketPort.cancelIssuedTicketByPayment(
                payment, payload.reason(), payload.actorType(), payload.actorId()))) {
      throwSagaFailure(payload, failedConsumers, failureCauses);
    }
    if (!processConsumer(
        payload,
        CONSUMER_NOTIFICATION,
        failedConsumers,
        failureCauses,
        () -> notificationPort.notifyRefundCompleted(payment, payload.reason()))) {
      throwSagaFailure(payload, failedConsumers, failureCauses);
    }
    processConsumer(
        payload,
        CONSUMER_RESALE,
        failedConsumers,
        failureCauses,
        () -> publishResaleOfferIfNeeded(payment));
    throwSagaFailureIfNeeded(payload, failedConsumers, failureCauses);
  }

  private void publishResaleOfferIfNeeded(Payment payment) {
    var reservation = payment.getReservation();
    if (reservation == null || reservation.getSeat() == null) {
      return;
    }
    boolean resaleOfferIssued = resalePort.issueOfferForReleasedSeat(reservation.getSeat());
    if (!resaleOfferIssued) {
      return;
    }
    seatEventPort.publish(
        new SeatStatusEvent(
            SeatEventType.SEAT_HELD,
            null,
            reservation.getGame().getId(),
            reservation.getSeat().getId(),
            reservation.getSeat().getStatus().name(),
            reservation.getStatus().name(),
            payment.getStatus().name(),
            reservation.getUserId(),
            reservation.getHoldExpiresAt(),
            now()));
  }

  private void withTraceId(PaymentDomainEventPayload payload, Runnable action) {
    String previousTraceId = MDC.get("traceId");
    if (payload.traceId() != null && !payload.traceId().isBlank()) {
      MDC.put("traceId", payload.traceId());
    }
    try {
      action.run();
    } finally {
      if (previousTraceId == null) {
        MDC.remove("traceId");
      } else {
        MDC.put("traceId", previousTraceId);
      }
    }
  }

  private boolean processConsumer(
      PaymentDomainEventPayload payload,
      String consumerName,
      List<String> failedConsumers,
      List<RuntimeException> failureCauses,
      Runnable action) {
    try {
      consumerInboxService.process(payload, consumerName, action);
      return true;
    } catch (RuntimeException exception) {
      failedConsumers.add(consumerName);
      failureCauses.add(exception);
      return false;
    }
  }

  private void throwSagaFailureIfNeeded(
      PaymentDomainEventPayload payload,
      List<String> failedConsumers,
      List<RuntimeException> failureCauses) {
    if (!failedConsumers.isEmpty()) {
      throwSagaFailure(payload, failedConsumers, failureCauses);
    }
  }

  private void throwSagaFailure(
      PaymentDomainEventPayload payload,
      List<String> failedConsumers,
      List<RuntimeException> failureCauses) {
    RuntimeException cause = failureCauses.isEmpty() ? null : failureCauses.get(0);
    throw new PaymentDomainEventSagaException(payload, failedConsumers, cause);
  }

  private OffsetDateTime now() {
    return OffsetDateTime.now(clock);
  }
}

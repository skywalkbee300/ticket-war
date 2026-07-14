package com.ticketwar.paymentservice.payment.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ticketwar.paymentservice.payment.domain.PaymentDomainEventType;
import com.ticketwar.paymentservice.payment.domain.PaymentMethodType;
import com.ticketwar.paymentservice.payment.domain.PaymentStatus;
import com.ticketwar.paymentservice.payment.domain.PaymentWebhookEventType;
import com.ticketwar.paymentservice.payment.dto.PaymentDomainEventPayload;
import com.ticketwar.paymentservice.payment.dto.PaymentOperationRequestDto;
import com.ticketwar.paymentservice.payment.dto.PaymentOperationResponseDto;
import com.ticketwar.paymentservice.payment.dto.PaymentProviderMetadataDto;
import com.ticketwar.paymentservice.payment.dto.PaymentSnapshotResponseDto;
import com.ticketwar.paymentservice.payment.dto.PaymentSnapshotUpsertRequestDto;
import com.ticketwar.paymentservice.payment.dto.PaymentWebhookRequestDto;
import com.ticketwar.paymentservice.payment.dto.PaymentWebhookResponseDto;
import com.ticketwar.paymentservice.payment.dto.PublicPaymentReceiptResponseDto;
import com.ticketwar.paymentservice.payment.dto.PublicPaymentResultResponseDto;
import com.ticketwar.paymentservice.payment.dto.PublicRefundablePaymentItemResponseDto;
import com.ticketwar.paymentservice.payment.dto.PublicRefundablePaymentListResponseDto;
import com.ticketwar.paymentservice.payment.repository.PaymentCommandStore;
import com.ticketwar.paymentservice.payment.repository.PaymentRecord;
import com.ticketwar.paymentservice.payment.repository.PaymentUpdateCommand;
import com.ticketwar.paymentservice.saga.PaymentSagaStore;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class PaymentOperationService {

  private static final String DEFAULT_PROVIDER_CODE = "TICKET_WAR_SANDBOX";
  private static final String DEFAULT_FAIL_REASON = "Payment failed";
  private static final String DEFAULT_CANCEL_REASON = "Payment cancelled";

  private final PaymentCommandStore paymentCommandStore;
  private final PaymentSagaStore paymentSagaStore;
  private final ObjectMapper objectMapper;
  private final Clock clock;

  public PaymentOperationService(
      PaymentCommandStore paymentCommandStore,
      PaymentSagaStore paymentSagaStore,
      ObjectMapper objectMapper,
      Clock clock) {
    this.paymentCommandStore = paymentCommandStore;
    this.paymentSagaStore = paymentSagaStore;
    this.objectMapper = objectMapper;
    this.clock = clock;
  }

  @Transactional(readOnly = true)
  public PaymentSnapshotResponseDto getPayment(String paymentRequestId) {
    return paymentCommandStore
        .findByPaymentRequestId(paymentRequestId)
        .map(this::toSnapshot)
        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Payment not found."));
  }

  @Transactional(readOnly = true)
  public PublicPaymentReceiptResponseDto getReceipt(Long userId, String paymentRequestId) {
    PaymentRecord payment = findPayment(paymentRequestId, false);
    if (userId == null || !userId.equals(payment.userId())) {
      throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Payment not found.");
    }
    return new PublicPaymentReceiptResponseDto(
        payment.paymentRequestId(),
        payment.status().name(),
        payment.receiptNumber(),
        payment.providerCode(),
        payment.providerTransactionId(),
        payment.paymentMethodType(),
        payment.paymentMethodLabel(),
        payment.amount(),
        payment.supplyAmount(),
        payment.vatAmount(),
        Boolean.TRUE.equals(payment.cashReceiptRequested()),
        Boolean.TRUE.equals(payment.taxInvoiceRequested()),
        payment.gameId(),
        payment.reservationId(),
        payment.seatId(),
        payment.requestedAt(),
        payment.respondedAt());
  }

  @Transactional
  public PublicPaymentResultResponseDto succeedForUser(
      Long userId, String paymentRequestId, String traceId) {
    requireOwner(userId, paymentRequestId);
    return toPublicResult(succeed(paymentRequestId, null, traceId));
  }

  @Transactional
  public PublicPaymentResultResponseDto failForUser(
      Long userId, String paymentRequestId, String reason, String traceId) {
    requireOwner(userId, paymentRequestId);
    return toPublicResult(
        fail(paymentRequestId, new PaymentOperationRequestDto(null, reason, null), traceId));
  }

  @Transactional
  public PublicPaymentResultResponseDto cancelForUser(
      Long userId, String paymentRequestId, String reason, String traceId) {
    PaymentRecord payment = requireOwner(userId, paymentRequestId);
    validateUserCancellation(payment);
    return toPublicResult(
        cancel(paymentRequestId, new PaymentOperationRequestDto(null, reason, null), traceId));
  }

  @Transactional(readOnly = true)
  public PublicRefundablePaymentListResponseDto getRefundablePayments(Long userId, Long gameId) {
    if (userId == null) {
      throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authentication is required.");
    }
    return new PublicRefundablePaymentListResponseDto(
        paymentCommandStore.findRefundableByUser(userId, gameId, now()).stream()
            .map(
                payment ->
                    new PublicRefundablePaymentItemResponseDto(
                        payment.paymentRequestId(),
                        payment.gameId(),
                        payment.seatId(),
                        payment.refundableUntil(),
                        payment.respondedAt()))
            .toList());
  }

  @Transactional
  public PaymentSnapshotResponseDto syncSnapshot(PaymentSnapshotUpsertRequestDto request) {
    PaymentStatus snapshotStatus = PaymentStatus.from(request.status());
    if (snapshotStatus == PaymentStatus.UNKNOWN) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unsupported payment status.");
    }
    return toSnapshot(paymentCommandStore.upsertSnapshot(request, now()));
  }

  @Transactional
  public PaymentOperationResponseDto succeed(
      String paymentRequestId, PaymentOperationRequestDto request, String traceId) {
    return applyTransition(
        paymentRequestId,
        request,
        PaymentWebhookEventType.PAYMENT_SUCCEEDED,
        "CHECKOUT",
        traceId,
        false);
  }

  @Transactional
  public PaymentOperationResponseDto fail(
      String paymentRequestId, PaymentOperationRequestDto request, String traceId) {
    return applyTransition(
        paymentRequestId,
        request,
        PaymentWebhookEventType.PAYMENT_FAILED,
        "CHECKOUT",
        traceId,
        false);
  }

  @Transactional
  public PaymentOperationResponseDto cancel(
      String paymentRequestId, PaymentOperationRequestDto request, String traceId) {
    return applyTransition(
        paymentRequestId,
        request,
        PaymentWebhookEventType.PAYMENT_CANCELLED,
        "CHECKOUT",
        traceId,
        false);
  }

  @Transactional
  public PaymentWebhookResponseDto handleWebhook(PaymentWebhookRequestDto request, String traceId) {
    OffsetDateTime receivedAt = now();
    PaymentWebhookEventType eventType = PaymentWebhookEventType.from(request.eventType());
    boolean acquired =
        paymentCommandStore.insertWebhookProcessingEvent(
            request.eventId(), request.paymentRequestId(), eventType.name(), receivedAt);
    if (!acquired) {
      PaymentRecord payment = findPayment(request.paymentRequestId(), false);
      return new PaymentWebhookResponseDto(
          request.eventId(),
          request.paymentRequestId(),
          eventType.name(),
          false,
          true,
          "DUPLICATE_EVENT",
          payment.status().name(),
          payment.respondedAt());
    }

    try {
      PaymentOperationResponseDto result =
          applyTransition(
              request.paymentRequestId(),
              new PaymentOperationRequestDto(
                  request.eventId(), request.reason(), request.providerMetadata()),
              eventType,
              "WEBHOOK",
              traceId,
              true);
      paymentCommandStore.markWebhookProcessed(request.eventId(), now(), result.ignoredReason());
      return new PaymentWebhookResponseDto(
          request.eventId(),
          request.paymentRequestId(),
          eventType.name(),
          result.applied(),
          false,
          result.ignoredReason(),
          result.status(),
          result.respondedAt());
    } catch (RuntimeException exception) {
      paymentCommandStore.markWebhookFailed(request.eventId(), now(), exception.getMessage());
      throw exception;
    }
  }

  private PaymentOperationResponseDto applyTransition(
      String paymentRequestId,
      PaymentOperationRequestDto request,
      PaymentWebhookEventType eventType,
      String actorType,
      String traceId,
      boolean webhook) {
    PaymentRecord payment = findPayment(paymentRequestId, true);
    PaymentStatus previousStatus = payment.status();
    PaymentStatus nextStatus = resolveNextStatus(previousStatus, eventType);
    if (nextStatus == null) {
      return ignored(payment, ignoredReason(previousStatus, eventType), webhook);
    }

    OffsetDateTime respondedAt = now();
    String reason = normalizeReason(request == null ? null : request.reason(), eventType);
    PaymentProviderMetadataDto metadata = request == null ? null : request.providerMetadata();
    PaymentProviderDefaults defaults = buildProviderDefaults(payment, metadata, nextStatus);
    PaymentRecord updated =
        paymentCommandStore.updatePayment(
            payment.paymentRequestId(),
            new PaymentUpdateCommand(
                nextStatus,
                nextStatus == PaymentStatus.SUCCESS ? null : reason,
                defaults.providerCode(),
                defaults.providerTransactionId(),
                defaults.paymentMethodType(),
                defaults.paymentMethodLabel(),
                defaults.receiptNumber(),
                defaults.supplyAmount(),
                defaults.vatAmount(),
                defaults.cashReceiptRequested(),
                defaults.taxInvoiceRequested(),
                respondedAt));
    publishDomainEvent(
        updated, eventTypeFor(previousStatus, nextStatus), reason, actorType, traceId);
    updateSaga(previousStatus, updated, respondedAt);
    return new PaymentOperationResponseDto(
        updated.paymentRequestId(),
        updated.reservationId(),
        updated.status().name(),
        true,
        false,
        null,
        updated.respondedAt());
  }

  private void updateSaga(
      PaymentStatus previousStatus, PaymentRecord payment, OffsetDateTime respondedAt) {
    if (payment.status() == PaymentStatus.SUCCESS) {
      paymentSagaStore.start(payment, respondedAt);
      return;
    }
    if (previousStatus == PaymentStatus.SUCCESS && payment.status() == PaymentStatus.CANCELLED) {
      paymentSagaStore.markCompensated(payment.paymentRequestId(), respondedAt);
    }
  }

  private PaymentRecord findPayment(String paymentRequestId, boolean forUpdate) {
    if (paymentRequestId == null || paymentRequestId.isBlank()) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Payment request id is required.");
    }
    return (forUpdate
            ? paymentCommandStore.findByPaymentRequestIdForUpdate(paymentRequestId.trim())
            : paymentCommandStore.findByPaymentRequestId(paymentRequestId.trim()))
        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Payment not found."));
  }

  private PaymentRecord requireOwner(Long userId, String paymentRequestId) {
    PaymentRecord payment = findPayment(paymentRequestId, false);
    if (userId == null || !userId.equals(payment.userId())) {
      throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Payment not found.");
    }
    return payment;
  }

  private void validateUserCancellation(PaymentRecord payment) {
    if (payment.status() != PaymentStatus.SUCCESS) {
      return;
    }
    if (Boolean.TRUE.equals(payment.settlementClosed())) {
      throw new ResponseStatusException(
          HttpStatus.CONFLICT, "A settled payment cannot be refunded.");
    }
    if (payment.refundableUntil() == null || !now().isBefore(payment.refundableUntil())) {
      throw new ResponseStatusException(HttpStatus.CONFLICT, "Payment refund deadline passed.");
    }
  }

  private PublicPaymentResultResponseDto toPublicResult(PaymentOperationResponseDto response) {
    boolean succeeded = "SUCCESS".equals(response.status());
    return new PublicPaymentResultResponseDto(
        response.paymentRequestId(),
        response.status(),
        succeeded ? "CONFIRMED" : "FAILED",
        succeeded ? "BOOKED" : "AVAILABLE",
        response.respondedAt());
  }

  private PaymentStatus resolveNextStatus(
      PaymentStatus current, PaymentWebhookEventType eventType) {
    if (current == PaymentStatus.READY) {
      return switch (eventType) {
        case PAYMENT_SUCCEEDED -> PaymentStatus.SUCCESS;
        case PAYMENT_FAILED, PAYMENT_TIMEOUT -> PaymentStatus.FAILED;
        case PAYMENT_CANCELLED -> PaymentStatus.CANCELLED;
      };
    }
    if (current == PaymentStatus.SUCCESS
        && eventType == PaymentWebhookEventType.PAYMENT_CANCELLED) {
      return PaymentStatus.CANCELLED;
    }
    return null;
  }

  private String ignoredReason(PaymentStatus current, PaymentWebhookEventType eventType) {
    if (current == PaymentStatus.SUCCESS
        && eventType == PaymentWebhookEventType.PAYMENT_SUCCEEDED) {
      return "ALREADY_SUCCESS";
    }
    if (current == PaymentStatus.CANCELLED
        && eventType == PaymentWebhookEventType.PAYMENT_CANCELLED) {
      return "ALREADY_CANCELLED";
    }
    if (current.isFinalized()) {
      return "FINALIZED_" + current.name();
    }
    return "UNSUPPORTED_FROM_" + current.name();
  }

  private PaymentOperationResponseDto ignored(
      PaymentRecord payment, String reason, boolean duplicate) {
    return new PaymentOperationResponseDto(
        payment.paymentRequestId(),
        payment.reservationId(),
        payment.status().name(),
        false,
        duplicate,
        reason,
        payment.respondedAt());
  }

  private PaymentDomainEventType eventTypeFor(
      PaymentStatus previousStatus, PaymentStatus nextStatus) {
    if (nextStatus == PaymentStatus.SUCCESS) {
      return PaymentDomainEventType.PAYMENT_SUCCEEDED;
    }
    if (previousStatus == PaymentStatus.SUCCESS && nextStatus == PaymentStatus.CANCELLED) {
      return PaymentDomainEventType.PAYMENT_REFUND_COMPLETED;
    }
    return PaymentDomainEventType.PAYMENT_FAILED;
  }

  private void publishDomainEvent(
      PaymentRecord payment,
      PaymentDomainEventType eventType,
      String reason,
      String actorType,
      String traceId) {
    OffsetDateTime occurredAt = now();
    String dedupeKey = toDedupeKey(eventType, payment.paymentRequestId());
    String eventId = "pay_evt_" + UUID.randomUUID().toString().replace("-", "");
    PaymentDomainEventPayload payload =
        new PaymentDomainEventPayload(
            eventId,
            eventType.eventType(),
            eventType.version(),
            occurredAt,
            payment.paymentId(),
            payment.paymentRequestId(),
            payment.reservationId(),
            payment.gameId(),
            payment.seatId(),
            payment.userId(),
            payment.amount(),
            payment.status().name(),
            payment.providerTransactionId(),
            payment.paymentMethodType(),
            payment.bookingChannel(),
            reason,
            actorType,
            null,
            dedupeKey,
            traceId);
    paymentCommandStore.insertDomainEvent(
        eventId,
        eventType.eventType(),
        eventType.version(),
        payment.paymentRequestId(),
        dedupeKey,
        toJson(payload),
        occurredAt);
  }

  private PaymentProviderDefaults buildProviderDefaults(
      PaymentRecord payment, PaymentProviderMetadataDto metadata, PaymentStatus nextStatus) {
    String providerCode = firstText(metadata == null ? null : metadata.providerCode(), null);
    String providerTransactionId =
        firstText(metadata == null ? null : metadata.providerTransactionId(), null);
    String paymentMethodType =
        normalizePaymentMethod(metadata == null ? null : metadata.paymentMethodType());
    String paymentMethodLabel =
        firstText(metadata == null ? null : metadata.paymentMethodLabel(), null);
    String receiptNumber = firstText(metadata == null ? null : metadata.receiptNumber(), null);
    Integer supplyAmount = metadata == null ? null : metadata.supplyAmount();
    Integer vatAmount = metadata == null ? null : metadata.vatAmount();
    Boolean cashReceiptRequested = metadata == null ? null : metadata.cashReceiptRequested();
    Boolean taxInvoiceRequested = metadata == null ? null : metadata.taxInvoiceRequested();

    if (nextStatus == PaymentStatus.SUCCESS) {
      providerCode = firstText(providerCode, payment.providerCode(), DEFAULT_PROVIDER_CODE);
      paymentMethodType =
          firstText(
              paymentMethodType, payment.paymentMethodType(), PaymentMethodType.UNKNOWN.name());
      if (receiptNumber == null && payment.receiptNumber() == null) {
        receiptNumber = "TW-" + payment.paymentRequestId();
      }
      if (supplyAmount == null && payment.supplyAmount() == null) {
        int normalizedAmount = Math.max(0, payment.amount() == null ? 0 : payment.amount());
        int calculatedVat = Math.round(normalizedAmount / 11.0f);
        vatAmount = vatAmount == null ? calculatedVat : vatAmount;
        supplyAmount = normalizedAmount - vatAmount;
      }
    }

    return new PaymentProviderDefaults(
        providerCode,
        providerTransactionId,
        paymentMethodType,
        paymentMethodLabel,
        receiptNumber,
        supplyAmount,
        vatAmount,
        cashReceiptRequested,
        taxInvoiceRequested);
  }

  private String normalizeReason(String reason, PaymentWebhookEventType eventType) {
    if (reason != null && !reason.isBlank()) {
      return reason.trim();
    }
    return switch (eventType) {
      case PAYMENT_SUCCEEDED -> null;
      case PAYMENT_FAILED, PAYMENT_TIMEOUT -> DEFAULT_FAIL_REASON;
      case PAYMENT_CANCELLED -> DEFAULT_CANCEL_REASON;
    };
  }

  private String normalizePaymentMethod(String value) {
    if (value == null || value.isBlank()) {
      return null;
    }
    return PaymentMethodType.from(value).name();
  }

  private String firstText(String... values) {
    for (String value : values) {
      if (value != null && !value.isBlank()) {
        return value.trim();
      }
    }
    return null;
  }

  private String toJson(PaymentDomainEventPayload payload) {
    try {
      return objectMapper.writeValueAsString(payload);
    } catch (JsonProcessingException exception) {
      throw new IllegalStateException(
          "Payment domain event payload cannot be serialized.", exception);
    }
  }

  private String toDedupeKey(PaymentDomainEventType eventType, String paymentRequestId) {
    String outcome =
        switch (eventType) {
          case PAYMENT_SUCCEEDED -> "succeeded";
          case PAYMENT_FAILED -> "failed";
          case PAYMENT_REFUND_COMPLETED -> "refund-completed";
        };
    return "payment:" + paymentRequestId + ":" + outcome + ":v" + eventType.version();
  }

  private PaymentSnapshotResponseDto toSnapshot(PaymentRecord payment) {
    return new PaymentSnapshotResponseDto(
        payment.paymentRequestId(),
        payment.reservationId(),
        payment.gameId(),
        payment.seatId(),
        payment.userId(),
        payment.amount(),
        payment.status().name(),
        payment.providerCode(),
        payment.providerTransactionId(),
        payment.paymentMethodType(),
        payment.paymentMethodLabel(),
        payment.receiptNumber(),
        payment.supplyAmount(),
        payment.vatAmount(),
        payment.cashReceiptRequested(),
        payment.taxInvoiceRequested(),
        payment.requestedAt(),
        payment.respondedAt());
  }

  private OffsetDateTime now() {
    return OffsetDateTime.now(clock);
  }

  private record PaymentProviderDefaults(
      String providerCode,
      String providerTransactionId,
      String paymentMethodType,
      String paymentMethodLabel,
      String receiptNumber,
      Integer supplyAmount,
      Integer vatAmount,
      Boolean cashReceiptRequested,
      Boolean taxInvoiceRequested) {}
}

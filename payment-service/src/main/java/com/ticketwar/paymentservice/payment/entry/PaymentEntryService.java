package com.ticketwar.paymentservice.payment.entry;

import com.ticketwar.paymentservice.payment.dto.PublicPaymentBatchEntryItemRequestDto;
import com.ticketwar.paymentservice.payment.dto.PublicPaymentBatchEntryRequestDto;
import com.ticketwar.paymentservice.payment.dto.PublicPaymentBatchEntryResponseDto;
import com.ticketwar.paymentservice.payment.dto.PublicPaymentEntryRequestDto;
import com.ticketwar.paymentservice.payment.dto.PublicPaymentEntryResponseDto;
import com.ticketwar.paymentservice.payment.entry.PaymentEntryReservationClient.ReservationBatchPrepareRequest;
import com.ticketwar.paymentservice.payment.entry.PaymentEntryReservationClient.ReservationPrepareItem;
import com.ticketwar.paymentservice.payment.entry.PaymentEntryReservationClient.ReservationPrepareRequest;
import com.ticketwar.paymentservice.payment.entry.PaymentEntryReservationClient.ReservationPrepareResponse;
import com.ticketwar.paymentservice.payment.repository.PaymentCommandStore;
import com.ticketwar.paymentservice.payment.repository.PaymentEntryCreateCommand;
import com.ticketwar.paymentservice.payment.repository.PaymentRecord;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class PaymentEntryService {

  private static final Logger log = LoggerFactory.getLogger(PaymentEntryService.class);

  private final PaymentCommandStore paymentCommandStore;
  private final PaymentEntryReservationClient reservationClient;
  private final Clock clock;

  public PaymentEntryService(
      PaymentCommandStore paymentCommandStore,
      PaymentEntryReservationClient reservationClient,
      Clock clock) {
    this.paymentCommandStore = paymentCommandStore;
    this.reservationClient = reservationClient;
    this.clock = clock;
  }

  @Transactional
  public PublicPaymentEntryResponseDto entry(Long userId, PublicPaymentEntryRequestDto request) {
    String idempotencyKey = normalizeKey(request.idempotencyKey());
    paymentCommandStore.lockIdempotencyKey(idempotencyKey);

    PaymentRecord existing = paymentCommandStore.findByIdempotencyKey(idempotencyKey).orElse(null);
    if (existing != null) {
      validateIdempotentRequest(
          userId, request.gameId(), request.seatId(), request.amount(), existing);
      return toResponse(existing, reservationClient.get(userId, existing.reservationId()));
    }

    ReservationPrepareResponse reservation =
        reservationClient.prepare(
            new ReservationPrepareRequest(
                userId,
                request.gameId(),
                request.seatId(),
                request.amount(),
                request.ticketType(),
                request.promotionCode(),
                request.deliveryMethod()));
    try {
      reservation = requireReservation(reservation);
      validatePreparedReservation(
          userId, request.gameId(), request.seatId(), request.amount(), reservation);
      PaymentRecord payment = insertPayment(idempotencyKey, reservation);
      return toResponse(payment, reservation);
    } catch (RuntimeException exception) {
      releasePrepared(userId, reservationIds(reservation), exception);
      throw exception;
    }
  }

  @Transactional
  public PublicPaymentBatchEntryResponseDto entryBatch(
      Long userId, PublicPaymentBatchEntryRequestDto request) {
    validateBatch(request);

    List<NormalizedItem> items =
        request.items().stream()
            .map(item -> new NormalizedItem(item, normalizeKey(item.idempotencyKey())))
            .toList();
    items.stream()
        .map(NormalizedItem::idempotencyKey)
        .sorted(Comparator.naturalOrder())
        .forEach(paymentCommandStore::lockIdempotencyKey);

    Map<String, PaymentRecord> paymentByKey = new HashMap<>();
    List<NormalizedItem> missing = new ArrayList<>();
    for (NormalizedItem item : items) {
      PaymentRecord existing =
          paymentCommandStore.findByIdempotencyKey(item.idempotencyKey()).orElse(null);
      if (existing == null) {
        missing.add(item);
      } else {
        validateIdempotentRequest(
            userId, request.gameId(), item.request().seatId(), item.request().amount(), existing);
        paymentByKey.put(item.idempotencyKey(), existing);
      }
    }

    Map<String, ReservationPrepareResponse> reservationByKey = new HashMap<>();
    List<Long> preparedReservationIds = new ArrayList<>();
    try {
      if (!missing.isEmpty()) {
        var prepared =
            reservationClient.prepareBatch(
                new ReservationBatchPrepareRequest(
                    userId, request.gameId(), missing.stream().map(this::toPrepareItem).toList()));
        if (prepared != null && prepared.reservations() != null) {
          prepared.reservations().stream()
              .filter(java.util.Objects::nonNull)
              .map(ReservationPrepareResponse::reservationId)
              .filter(java.util.Objects::nonNull)
              .forEach(preparedReservationIds::add);
        }
        if (prepared == null
            || prepared.reservations() == null
            || prepared.reservations().size() != missing.size()) {
          throw new ResponseStatusException(
              HttpStatus.BAD_GATEWAY, "Reservation batch preparation returned an invalid result.");
        }
        for (int index = 0; index < missing.size(); index++) {
          NormalizedItem item = missing.get(index);
          ReservationPrepareResponse reservation =
              requireReservation(prepared.reservations().get(index));
          validatePreparedReservation(
              userId,
              request.gameId(),
              item.request().seatId(),
              item.request().amount(),
              reservation);
          reservationByKey.put(item.idempotencyKey(), reservation);
          paymentByKey.put(
              item.idempotencyKey(), insertPayment(item.idempotencyKey(), reservation));
        }
      }

      List<PublicPaymentEntryResponseDto> responses = new ArrayList<>();
      for (NormalizedItem item : items) {
        PaymentRecord payment = paymentByKey.get(item.idempotencyKey());
        ReservationPrepareResponse reservation = reservationByKey.get(item.idempotencyKey());
        if (reservation == null) {
          reservation = reservationClient.get(userId, payment.reservationId());
        }
        responses.add(toResponse(payment, requireReservation(reservation)));
      }
      return new PublicPaymentBatchEntryResponseDto(responses);
    } catch (RuntimeException exception) {
      releasePrepared(userId, preparedReservationIds, exception);
      throw exception;
    }
  }

  private PaymentRecord insertPayment(
      String idempotencyKey, ReservationPrepareResponse reservation) {
    String paymentRequestId = "pay_" + UUID.randomUUID().toString().replace("-", "");
    return paymentCommandStore.insertEntry(
        new PaymentEntryCreateCommand(
            paymentRequestId,
            idempotencyKey,
            reservation.reservationId(),
            reservation.gameId(),
            reservation.seatId(),
            reservation.userId(),
            reservation.priceSnapshot(),
            defaultText(reservation.bookingChannel(), "ONLINE"),
            defaultText(reservation.bookingAudienceType(), "GENERAL"),
            reservation.refundableUntil(),
            reservation.settlementClosed(),
            OffsetDateTime.now(clock)));
  }

  private ReservationPrepareItem toPrepareItem(NormalizedItem item) {
    PublicPaymentBatchEntryItemRequestDto request = item.request();
    return new ReservationPrepareItem(
        request.seatId(),
        request.amount(),
        request.ticketType(),
        request.promotionCode(),
        request.deliveryMethod());
  }

  private void validateBatch(PublicPaymentBatchEntryRequestDto request) {
    HashSet<Long> seatIds = new HashSet<>();
    HashSet<String> idempotencyKeys = new HashSet<>();
    for (PublicPaymentBatchEntryItemRequestDto item : request.items()) {
      String key = normalizeKey(item.idempotencyKey());
      if (!seatIds.add(item.seatId()) || !idempotencyKeys.add(key)) {
        throw new ResponseStatusException(
            HttpStatus.BAD_REQUEST, "Duplicate seatId or idempotencyKey is not allowed.");
      }
    }
  }

  private void validateIdempotentRequest(
      Long userId, Long gameId, Long seatId, Integer amount, PaymentRecord payment) {
    if (!payment.userId().equals(userId)) {
      throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Payment not found.");
    }
    if (!payment.gameId().equals(gameId)
        || !payment.seatId().equals(seatId)
        || !payment.amount().equals(amount)) {
      throw new ResponseStatusException(
          HttpStatus.CONFLICT, "Idempotency key was already used for another payment request.");
    }
  }

  private void validatePreparedReservation(
      Long userId,
      Long gameId,
      Long seatId,
      Integer amount,
      ReservationPrepareResponse reservation) {
    if (!userId.equals(reservation.userId())
        || !gameId.equals(reservation.gameId())
        || !seatId.equals(reservation.seatId())
        || !amount.equals(reservation.priceSnapshot())) {
      throw new ResponseStatusException(
          HttpStatus.BAD_GATEWAY, "Reservation preparation response did not match the request.");
    }
  }

  private ReservationPrepareResponse requireReservation(ReservationPrepareResponse response) {
    if (response == null || response.reservationId() == null) {
      throw new ResponseStatusException(
          HttpStatus.BAD_GATEWAY, "Reservation preparation returned an empty response.");
    }
    return response;
  }

  private PublicPaymentEntryResponseDto toResponse(
      PaymentRecord payment, ReservationPrepareResponse reservation) {
    return new PublicPaymentEntryResponseDto(
        payment.paymentRequestId(),
        reservation.reservationId(),
        reservation.seatId(),
        payment.status().name(),
        reservation.reservationStatus(),
        reservation.seatStatus(),
        reservation.holdExpiresAt());
  }

  private void releasePrepared(
      Long userId, List<Long> reservationIds, RuntimeException originalException) {
    if (reservationIds.isEmpty()) {
      return;
    }
    try {
      reservationClient.release(userId, reservationIds);
    } catch (RuntimeException releaseException) {
      originalException.addSuppressed(releaseException);
      log.error(
          "Payment entry compensation failed: userId={}, reservationIds={}",
          userId,
          reservationIds,
          releaseException);
    }
  }

  private List<Long> reservationIds(ReservationPrepareResponse reservation) {
    if (reservation == null || reservation.reservationId() == null) {
      return List.of();
    }
    return List.of(reservation.reservationId());
  }

  private String normalizeKey(String value) {
    if (value == null || value.isBlank()) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Idempotency key is required.");
    }
    String normalized = value.trim();
    if (normalized.length() > 160) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "Idempotency key must be at most 160 characters.");
    }
    return normalized;
  }

  private String defaultText(String value, String fallback) {
    return value == null || value.isBlank() ? fallback : value.trim();
  }

  private record NormalizedItem(
      PublicPaymentBatchEntryItemRequestDto request, String idempotencyKey) {}
}

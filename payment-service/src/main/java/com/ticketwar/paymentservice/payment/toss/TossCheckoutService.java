package com.ticketwar.paymentservice.payment.toss;

import com.fasterxml.jackson.databind.JsonNode;
import com.ticketwar.paymentservice.payment.checkout.PaymentCheckoutSessionStore;
import com.ticketwar.paymentservice.payment.checkout.PaymentCheckoutTokenCodec;
import com.ticketwar.paymentservice.payment.checkout.PaymentCheckoutTokenPayload;
import com.ticketwar.paymentservice.payment.config.PaymentCheckoutProperties;
import com.ticketwar.paymentservice.payment.domain.PaymentStatus;
import com.ticketwar.paymentservice.payment.dto.*;
import com.ticketwar.paymentservice.payment.entry.PaymentEntryReservationClient;
import com.ticketwar.paymentservice.payment.repository.PaymentCommandStore;
import com.ticketwar.paymentservice.payment.repository.PaymentRecord;
import com.ticketwar.paymentservice.payment.service.PaymentOperationService;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.HashSet;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.util.UriComponentsBuilder;

@Service
public class TossCheckoutService {
  private final TossProperties properties;
  private final TossApiClient client;
  private final TossOrderStore orders;
  private final PaymentCommandStore payments;
  private final PaymentOperationService operations;
  private final PaymentEntryReservationClient reservations;
  private final PaymentCheckoutTokenCodec tokens;
  private final PaymentCheckoutSessionStore sessions;
  private final PaymentCheckoutProperties checkout;
  private final Clock clock;

  public TossCheckoutService(
      TossProperties properties,
      TossApiClient client,
      TossOrderStore orders,
      PaymentCommandStore payments,
      PaymentOperationService operations,
      PaymentEntryReservationClient reservations,
      PaymentCheckoutTokenCodec tokens,
      PaymentCheckoutSessionStore sessions,
      PaymentCheckoutProperties checkout,
      Clock clock) {
    this.properties = properties;
    this.client = client;
    this.orders = orders;
    this.payments = payments;
    this.operations = operations;
    this.reservations = reservations;
    this.tokens = tokens;
    this.sessions = sessions;
    this.checkout = checkout;
    this.clock = clock;
  }

  @Transactional
  public Context context(Long userId, String token) {
    properties.requireTestKeys();
    var payload = ownedToken(userId, token);
    orders.lockPayments(payload.paymentRequestIds());
    List<PaymentRecord> targets =
        payload.paymentRequestIds().stream().map(id -> ownedPayment(userId, id)).toList();
    if (targets.stream().anyMatch(p -> p.status() != PaymentStatus.READY))
      throw conflict("Payment is no longer ready.");
    int amount = targets.stream().mapToInt(PaymentRecord::amount).reduce(0, Math::addExact);
    if (amount <= 0) throw conflict("Toss requires a positive payment amount.");
    String orderId = "tw_" + payload.jti();
    var order =
        new TossOrderStore.Order(
            orderId,
            payload.jti(),
            userId,
            payload.gameId(),
            amount,
            payload.paymentRequestIds(),
            null,
            "READY");
    var existingId = orders.orderIdForPayment(payload.paymentRequestIds().getFirst());
    if (existingId.isPresent()) {
      order = orders.find(existingId.get(), true).orElseThrow(this::notFound);
      if (!order.userId().equals(userId)
          || !order.gameId().equals(payload.gameId())
          || !new HashSet<>(order.paymentIds()).equals(new HashSet<>(payload.paymentRequestIds()))
          || order.amount() != amount
          || !"READY".equals(order.status())
          || order.paymentKey() != null) {
        throw conflict("Existing Toss order does not match checkout.");
      }
      orderId = order.orderId();
    }
    orders.register(order, now());
    String callback =
        UriComponentsBuilder.fromUriString(checkout.getFrontendBaseUrl())
            .path("/payments/checkout/toss")
            .queryParam("token", token)
            .queryParam("gameId", payload.gameId())
            .build()
            .toUriString();
    return new Context(
        properties.getClientKey(),
        orderId,
        "야구 경기 티켓 " + targets.size() + "매",
        amount,
        callback + "&result=success",
        callback + "&result=fail",
        java.time.OffsetDateTime.ofInstant(
            java.time.Instant.ofEpochSecond(payload.expiresAtEpochSeconds()),
            java.time.ZoneOffset.UTC));
  }

  @Transactional
  public PublicCheckoutCompleteResponseDto confirm(
      Long userId, ConfirmRequest request, String traceId) {
    properties.requireTestKeys();
    var payload = ownedToken(userId, request.checkoutToken());
    orders.lockPayments(payload.paymentRequestIds());
    var order = orders.find(request.orderId(), true).orElseThrow(this::notFound);
    if (!order.userId().equals(userId)
        || !order.gameId().equals(payload.gameId())
        || !new HashSet<>(order.paymentIds()).equals(new HashSet<>(payload.paymentRequestIds())))
      throw notFound();
    if (request.amount() != order.amount()) throw conflict("Toss order amount mismatch.");
    if ("CANCELLED".equals(order.status())) throw conflict("Order was cancelled.");
    if (order.paymentKey() != null && !order.paymentKey().equals(request.paymentKey()))
      throw conflict("Payment key mismatch.");
    if ("PAID".equals(order.status())) return completed(order, traceId);
    // Query first so a retry after a DB rollback can recover an already approved payment.
    JsonNode provider = client.lookup(request.paymentKey());
    validateProvider(order, request.paymentKey(), provider);
    if (!activeReservations(order)) {
      if ("DONE".equals(provider.path("status").asText()))
        return refundExpired(order, provider, traceId);
      throw conflict("Reservation hold has expired.");
    }
    if (!"DONE".equals(provider.path("status").asText())) {
      if (!"IN_PROGRESS".equals(provider.path("status").asText())) {
        throw conflict("Payment is not awaiting approval. Check the payment status.");
      }
      provider = client.confirm(request.paymentKey(), order.orderId(), order.amount());
      validateProvider(order, request.paymentKey(), provider);
    }
    if (!"DONE".equals(provider.path("status").asText()))
      throw conflict("Payment has not been approved.");
    if (!activeReservations(order)) return refundExpired(order, provider, traceId);
    for (String id : order.paymentIds()) {
      operations.handleWebhook(
          new PaymentWebhookRequestDto(
              "toss-approved:" + order.orderId() + ":" + id,
              id,
              "PAYMENT_SUCCEEDED",
              null,
              metadata(provider)),
          traceId);
    }
    sessions.invalidateVerifiedOrder(payload.jti(), now());
    orders.mark(order.orderId(), request.paymentKey(), "PAID", now());
    return completed(order, traceId);
  }

  @Transactional
  public PublicPaymentBatchResultResponseDto cancel(
      Long userId, List<String> ids, String reason, String traceId) {
    return cancelOrder(userId, ids, reason, traceId, false);
  }

  @Transactional
  public PublicPaymentBatchResultResponseDto compensate(
      String paymentId, String reason, String traceId) {
    String orderId = orders.orderIdForPayment(paymentId).orElseThrow(this::notFound);
    var order = orders.find(orderId, false).orElseThrow(this::notFound);
    return cancelOrder(order.userId(), order.paymentIds(), reason, traceId, true);
  }

  private PublicPaymentBatchResultResponseDto cancelOrder(
      Long userId, List<String> ids, String reason, String traceId, boolean compensation) {
    if (ids == null || ids.isEmpty() || new HashSet<>(ids).size() != ids.size())
      throw conflict("Invalid cancellation selection.");
    orders.lockPayments(ids);
    for (String id : ids) ownedPayment(userId, id);
    String orderId = orders.orderIdForPayment(ids.getFirst()).orElseThrow(this::notFound);
    var order = orders.find(orderId, true).orElseThrow(this::notFound);
    if (!order.userId().equals(userId)) throw notFound();
    if (!new HashSet<>(ids).equals(new HashSet<>(order.paymentIds()))) {
      throw conflict("Toss test orders must be cancelled in full. Select every seat in the order.");
    }
    if (!"PAID".equals(order.status()) && !"CANCELLED".equals(order.status()))
      throw conflict("Approved Toss payment is required.");
    if ("PAID".equals(order.status())) {
      for (String id : ids) {
        var payment = ownedPayment(userId, id);
        if (payment.status() != PaymentStatus.SUCCESS
            || (!compensation
                && (Boolean.TRUE.equals(payment.settlementClosed())
                    || payment.refundableUntil() == null
                    || !now().isBefore(payment.refundableUntil())))) {
          throw conflict("Payment cannot be refunded under the current policy.");
        }
      }
      JsonNode provider = client.lookup(order.paymentKey());
      validateProvider(order, order.paymentKey(), provider);
      if (!"CANCELED".equals(provider.path("status").asText())) {
        provider =
            client.cancel(
                order.paymentKey(),
                order.orderId(),
                reason == null || reason.isBlank() ? "사용자 예매 취소" : reason);
        validateProvider(order, order.paymentKey(), provider);
      }
      if (!"CANCELED".equals(provider.path("status").asText())
          || provider.path("balanceAmount").asInt(-1) != 0) {
        throw conflict("Provider cancellation is not complete.");
      }
      for (String id : ids)
        operations.handleWebhook(
            new PaymentWebhookRequestDto(
                "toss-cancelled:" + order.orderId() + ":" + id,
                id,
                "PAYMENT_CANCELLED",
                reason,
                metadata(provider)),
            traceId);
      orders.mark(orderId, order.paymentKey(), "CANCELLED", now());
    }
    return new PublicPaymentBatchResultResponseDto(
        ids.stream()
            .map(
                id -> {
                  var p = ownedPayment(userId, id);
                  return new PublicPaymentResultResponseDto(
                      id, p.status().name(), null, null, p.respondedAt());
                })
            .toList());
  }

  public boolean ownsPayment(String id) {
    return orders.orderIdForPayment(id).isPresent();
  }

  @Transactional
  public void reconcileWebhook(String orderId, String paymentKey, String traceId) {
    if (orderId == null || paymentKey == null) throw conflict("Invalid Toss event.");
    var order = orders.find(orderId, true).orElse(null);
    if (order == null) return;
    if (order.paymentKey() != null && !order.paymentKey().equals(paymentKey))
      throw conflict("Payment key mismatch.");
    JsonNode provider = client.lookup(paymentKey);
    validateProvider(order, paymentKey, provider);
    String status = provider.path("status").asText();
    if ("DONE".equals(status) && "READY".equals(order.status())) {
      boolean active = activeReservations(order);
      if (!active) {
        provider = client.cancel(paymentKey, orderId, "좌석 선점 만료 후 승인된 결제 취소");
        validateProvider(order, paymentKey, provider);
        if (!"CANCELED".equals(provider.path("status").asText())
            || provider.path("balanceAmount").asInt(-1) != 0)
          throw conflict("Expired order refund is pending.");
        status = "CANCELED";
      } else {
        for (String id : order.paymentIds())
          operations.handleWebhook(
              new PaymentWebhookRequestDto(
                  "toss-approved:" + orderId + ":" + id,
                  id,
                  "PAYMENT_SUCCEEDED",
                  null,
                  metadata(provider)),
              traceId);
        orders.mark(orderId, paymentKey, "PAID", now());
        sessions.invalidateVerifiedOrder(order.jti(), now());
      }
    }
    if ("CANCELED".equals(status) && !"CANCELLED".equals(order.status())) {
      if (provider.path("balanceAmount").asInt(-1) != 0)
        throw conflict("Provider cancellation is not complete.");
      for (String id : order.paymentIds())
        operations.handleWebhook(
            new PaymentWebhookRequestDto(
                "toss-cancelled:" + orderId + ":" + id,
                id,
                "PAYMENT_CANCELLED",
                "Provider verified cancellation",
                metadata(provider)),
            traceId);
      orders.mark(orderId, paymentKey, "CANCELLED", now());
      sessions.invalidateVerifiedOrder(order.jti(), now());
    }
  }

  private boolean activeReservations(TossOrderStore.Order order) {
    return order.paymentIds().stream()
        .allMatch(
            id -> {
              var payment = ownedPayment(order.userId(), id);
              var reservation = reservations.get(order.userId(), payment.reservationId());
              return payment.status() == PaymentStatus.READY
                  && "PAYMENT_PENDING".equals(reservation.reservationStatus())
                  && reservation.holdExpiresAt() != null
                  && now().isBefore(reservation.holdExpiresAt());
            });
  }

  private PublicCheckoutCompleteResponseDto refundExpired(
      TossOrderStore.Order order, JsonNode provider, String traceId) {
    String key = provider.path("paymentKey").asText();
    JsonNode cancelled = client.cancel(key, order.orderId(), "좌석 선점 만료로 결제 취소");
    validateProvider(order, key, cancelled);
    if (!"CANCELED".equals(cancelled.path("status").asText())
        || cancelled.path("balanceAmount").asInt(-1) != 0)
      throw conflict("Expired order refund is pending.");
    for (String id : order.paymentIds())
      operations.handleWebhook(
          new PaymentWebhookRequestDto(
              "toss-cancelled:" + order.orderId() + ":" + id,
              id,
              "PAYMENT_CANCELLED",
              "Hold expired",
              metadata(cancelled)),
          traceId);
    orders.mark(order.orderId(), key, "CANCELLED", now());
    sessions.invalidateVerifiedOrder(order.jti(), now());
    var items =
        order.paymentIds().stream()
            .map(
                id ->
                    new PublicCheckoutResultItemDto(
                        id,
                        ownedPayment(order.userId(), id).seatId(),
                        "CANCELLED",
                        null,
                        null,
                        true,
                        true,
                        null))
            .toList();
    return new PublicCheckoutCompleteResponseDto(
        order.gameId(), "CANCEL", true, items.size(), items);
  }

  private PublicCheckoutCompleteResponseDto completed(TossOrderStore.Order order, String traceId) {
    var items =
        order.paymentIds().stream()
            .map(
                id -> {
                  var p = ownedPayment(order.userId(), id);
                  return new PublicCheckoutResultItemDto(
                      id,
                      p.seatId(),
                      p.status().name(),
                      null,
                      null,
                      p.status() == PaymentStatus.SUCCESS,
                      p.status() == PaymentStatus.SUCCESS,
                      null);
                })
            .toList();
    int applied = (int) items.stream().filter(PublicCheckoutResultItemDto::applied).count();
    return new PublicCheckoutCompleteResponseDto(
        order.gameId(), "SUCCESS", applied == items.size(), applied, items);
  }

  private void validateProvider(TossOrderStore.Order order, String key, JsonNode provider) {
    if (provider == null
        || !key.equals(provider.path("paymentKey").asText())
        || !order.orderId().equals(provider.path("orderId").asText())
        || order.amount() != provider.path("totalAmount").asInt(-1)
        || !"KRW".equals(provider.path("currency").asText()))
      throw conflict("Toss response does not match the saved order.");
  }

  private PaymentProviderMetadataDto metadata(JsonNode payment) {
    return new PaymentProviderMetadataDto(
        "TOSS_PAYMENTS",
        payment.path("paymentKey").asText(),
        "간편결제".equals(payment.path("method").asText()) ? "EASY_PAY" : "CARD",
        payment.path("method").asText(),
        payment.path("card").path("approveNo").asText(payment.path("orderId").asText()),
        null,
        null,
        null,
        null);
  }

  private PaymentCheckoutTokenPayload ownedToken(Long userId, String token) {
    var p = tokens.decodeAndValidate(token);
    if (userId == null || !userId.equals(p.userId())) throw notFound();
    if (!"TOSS_PAYMENTS".equals(p.provider())) throw conflict("Toss checkout token is required.");
    return p;
  }

  private PaymentRecord ownedPayment(Long userId, String id) {
    var p = payments.findByPaymentRequestId(id).orElseThrow(this::notFound);
    if (userId == null || !userId.equals(p.userId())) throw notFound();
    return p;
  }

  private OffsetDateTime now() {
    return OffsetDateTime.now(clock);
  }

  private ResponseStatusException notFound() {
    return new ResponseStatusException(HttpStatus.NOT_FOUND, "Payment not found.");
  }

  private ResponseStatusException conflict(String message) {
    return new ResponseStatusException(HttpStatus.CONFLICT, message);
  }

  public record Context(
      String clientKey,
      String orderId,
      String orderName,
      int amount,
      String successUrl,
      String failUrl,
      OffsetDateTime expiresAt) {}

  public record ConfirmRequest(
      @jakarta.validation.constraints.NotBlank String checkoutToken,
      @jakarta.validation.constraints.NotBlank String paymentKey,
      @jakarta.validation.constraints.NotBlank String orderId,
      @jakarta.validation.constraints.Positive int amount) {}
}

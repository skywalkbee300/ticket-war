package com.ticketwar.paymentservice.payment.checkout;

import com.ticketwar.paymentservice.payment.config.PaymentCheckoutProperties;
import com.ticketwar.paymentservice.payment.domain.PaymentStatus;
import com.ticketwar.paymentservice.payment.dto.PaymentProviderMetadataDto;
import com.ticketwar.paymentservice.payment.dto.PaymentWebhookRequestDto;
import com.ticketwar.paymentservice.payment.dto.PaymentWebhookResponseDto;
import com.ticketwar.paymentservice.payment.dto.PublicCheckoutCompleteRequestDto;
import com.ticketwar.paymentservice.payment.dto.PublicCheckoutCompleteResponseDto;
import com.ticketwar.paymentservice.payment.dto.PublicCheckoutPrepareRequestDto;
import com.ticketwar.paymentservice.payment.dto.PublicCheckoutPrepareResponseDto;
import com.ticketwar.paymentservice.payment.dto.PublicCheckoutResultItemDto;
import com.ticketwar.paymentservice.payment.repository.PaymentCommandStore;
import com.ticketwar.paymentservice.payment.repository.PaymentRecord;
import com.ticketwar.paymentservice.payment.service.PaymentOperationService;
import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.util.UriComponentsBuilder;

@Service
public class PaymentCheckoutService {
  private static final String TOKEN_VERSION = "v1";
  private final PaymentCheckoutProperties properties;
  private final PaymentCommandStore paymentStore;
  private final PaymentCheckoutTokenCodec tokenCodec;
  private final PaymentCheckoutSessionStore sessionStore;
  private final PaymentOperationService paymentOperationService;
  private final Clock clock;
  private final com.ticketwar.paymentservice.payment.entry.PaymentEntryReservationClient
      reservations;

  public PaymentCheckoutService(
      PaymentCheckoutProperties properties,
      PaymentCommandStore paymentStore,
      PaymentCheckoutTokenCodec tokenCodec,
      PaymentCheckoutSessionStore sessionStore,
      PaymentOperationService paymentOperationService,
      Clock clock,
      com.ticketwar.paymentservice.payment.entry.PaymentEntryReservationClient reservations) {
    this.properties = properties;
    this.paymentStore = paymentStore;
    this.tokenCodec = tokenCodec;
    this.sessionStore = sessionStore;
    this.paymentOperationService = paymentOperationService;
    this.clock = clock;
    this.reservations = reservations;
  }

  @Transactional
  public PublicCheckoutPrepareResponseDto prepare(
      Long userId, PublicCheckoutPrepareRequestDto request) {
    List<PaymentRecord> targets =
        validateTargets(userId, request.gameId(), request.paymentRequestIds());
    List<String> ids = targets.stream().map(PaymentRecord::paymentRequestId).toList();
    long expiresEpoch = Instant.now(clock).plusSeconds(properties.getTtlSeconds()).getEpochSecond();
    for (var target : targets) {
      var hold = reservations.get(userId, target.reservationId());
      if (hold == null
          || hold.holdExpiresAt() == null
          || !"PAYMENT_PENDING".equals(hold.reservationStatus())
          || !Instant.now(clock).isBefore(hold.holdExpiresAt().toInstant())) {
        throw new ResponseStatusException(HttpStatus.CONFLICT, "Payment hold expired.");
      }
      expiresEpoch = Math.min(expiresEpoch, hold.holdExpiresAt().toEpochSecond());
    }
    OffsetDateTime expiresAt =
        OffsetDateTime.ofInstant(Instant.ofEpochSecond(expiresEpoch), ZoneOffset.UTC);
    PaymentCheckoutTokenPayload payload =
        new PaymentCheckoutTokenPayload(
            UUID.randomUUID().toString().replace("-", ""),
            userId,
            request.gameId(),
            properties.getProvider(),
            ids,
            normalize(request.paymentMethodType()),
            normalize(request.paymentMethodLabel()),
            expiresEpoch,
            TOKEN_VERSION);
    String token = tokenCodec.encode(payload);
    sessionStore.register(payload, expiresAt);
    String callback = callbackUrl(token, request.gameId(), properties.getProvider());
    String checkoutUrl = checkoutUrl(token, request.gameId(), properties.getProvider(), callback);
    int total = targets.stream().mapToInt(PaymentRecord::amount).sum();
    return new PublicCheckoutPrepareResponseDto(
        token, expiresAt, properties.getProvider(), checkoutUrl, callback, ids.size(), total);
  }

  @Transactional
  public PublicCheckoutCompleteResponseDto complete(
      Long userId, PublicCheckoutCompleteRequestDto request, String traceId) {
    PaymentCheckoutTokenPayload payload = tokenCodec.decodeAndValidate(request.checkoutToken());
    if (userId == null || !userId.equals(payload.userId())) throw notFound();
    if (request.provider() != null && !payload.provider().equalsIgnoreCase(request.provider())) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Checkout provider mismatch.");
    }
    if (!"TICKET_WAR_SANDBOX".equalsIgnoreCase(payload.provider())) {
      throw new ResponseStatusException(
          HttpStatus.CONFLICT,
          "Live provider confirmation must be processed by a verified webhook.");
    }
    String outcome = resolveOutcome(request.outcome(), request.providerStatus());
    OffsetDateTime now = OffsetDateTime.now(clock);
    List<PublicCheckoutResultItemDto> results = new ArrayList<>();
    for (String paymentRequestId : payload.paymentRequestIds()) {
      PaymentRecord payment = requireOwnedPayment(userId, paymentRequestId);
      PaymentWebhookResponseDto response =
          paymentOperationService.handleWebhook(
              new PaymentWebhookRequestDto(
                  "checkout:" + payload.jti() + ":" + paymentRequestId,
                  paymentRequestId,
                  eventType(outcome),
                  request.reason(),
                  new PaymentProviderMetadataDto(
                      payload.provider(),
                      request.providerTransactionId(),
                      first(request.paymentMethodType(), payload.paymentMethodType()),
                      first(request.paymentMethodLabel(), payload.paymentMethodLabel()),
                      request.receiptNumber(),
                      request.supplyAmount(),
                      request.vatAmount(),
                      request.cashReceiptRequested(),
                      request.taxInvoiceRequested())),
              traceId);
      results.add(
          new PublicCheckoutResultItemDto(
              paymentRequestId,
              payment.seatId(),
              response.paymentStatus(),
              "PAYMENT_PENDING",
              "HELD",
              response.applied(),
              response.applied(),
              response.ignoredReason()));
    }
    // The webhook ledger is idempotent, so state application can safely precede the one-time
    // session consume. A failure rolls this transaction back and leaves the session retryable.
    sessionStore.consume(payload, now);
    int applied = (int) results.stream().filter(PublicCheckoutResultItemDto::applied).count();
    return new PublicCheckoutCompleteResponseDto(
        payload.gameId(), outcome, applied == results.size(), applied, results);
  }

  private List<PaymentRecord> validateTargets(Long userId, Long gameId, List<String> requestedIds) {
    if (userId == null || gameId == null || requestedIds == null || requestedIds.isEmpty())
      throw notFound();
    List<String> ids = new ArrayList<>(new LinkedHashSet<>(requestedIds));
    if (ids.stream().anyMatch(id -> id == null || id.isBlank())) throw badRequest();
    Map<String, PaymentRecord> found =
        paymentStore.findByPaymentRequestIds(ids).stream()
            .collect(Collectors.toMap(PaymentRecord::paymentRequestId, Function.identity()));
    List<PaymentRecord> ordered = new ArrayList<>();
    for (String id : ids) {
      PaymentRecord payment = found.get(id);
      if (payment == null || !userId.equals(payment.userId())) throw notFound();
      if (!gameId.equals(payment.gameId()) || payment.status() != PaymentStatus.READY)
        throw badRequest();
      ordered.add(payment);
    }
    return ordered;
  }

  private PaymentRecord requireOwnedPayment(Long userId, String id) {
    PaymentRecord payment = paymentStore.findByPaymentRequestId(id).orElseThrow(this::notFound);
    if (!userId.equals(payment.userId())) throw notFound();
    return payment;
  }

  private String resolveOutcome(String outcome, String providerStatus) {
    String value = first(outcome, providerStatus);
    if (value == null) throw badRequest();
    return switch (value.trim().toUpperCase(Locale.ROOT)) {
      case "SUCCESS", "PAID", "APPROVED" -> "SUCCESS";
      case "FAIL", "FAILED", "DECLINED" -> "FAIL";
      case "CANCEL", "CANCELLED", "CANCELED" -> "CANCEL";
      default -> throw badRequest();
    };
  }

  private String eventType(String outcome) {
    return switch (outcome) {
      case "SUCCESS" -> "PAYMENT_SUCCEEDED";
      case "FAIL" -> "PAYMENT_FAILED";
      default -> "PAYMENT_CANCELLED";
    };
  }

  private String checkoutUrl(String token, Long gameId, String provider, String callback) {
    if ("TOSS_PAYMENTS".equalsIgnoreCase(provider)) {
      return UriComponentsBuilder.fromUriString(properties.getFrontendBaseUrl())
          .path("/payments/checkout/toss")
          .queryParam("token", token)
          .queryParam("gameId", gameId)
          .build()
          .toUriString();
    }
    String base =
        "TICKET_WAR_SANDBOX".equalsIgnoreCase(provider)
            ? properties.getFrontendBaseUrl() + properties.getSandboxPath()
            : properties.getLiveCheckoutBaseUrl();
    return UriComponentsBuilder.fromUriString(base)
        .queryParam("token", token)
        .queryParam("gameId", gameId)
        .queryParam("provider", provider)
        .queryParam("callbackUrl", callback)
        .toUriString();
  }

  private String callbackUrl(String token, Long gameId, String provider) {
    return UriComponentsBuilder.fromUriString(properties.getFrontendBaseUrl())
        .path(properties.getCallbackPath())
        .queryParam("token", token)
        .queryParam("gameId", gameId)
        .queryParam("provider", provider)
        .toUriString();
  }

  private String first(String first, String second) {
    return normalize(first) != null ? normalize(first) : normalize(second);
  }

  private String normalize(String value) {
    return value == null || value.isBlank() ? null : value.trim();
  }

  private ResponseStatusException notFound() {
    return new ResponseStatusException(HttpStatus.NOT_FOUND, "Payment not found.");
  }

  private ResponseStatusException badRequest() {
    return new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid checkout request.");
  }
}

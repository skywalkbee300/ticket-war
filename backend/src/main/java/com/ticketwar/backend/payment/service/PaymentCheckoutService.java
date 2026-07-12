package com.ticketwar.backend.payment.service;

import com.ticketwar.backend.global.exception.BusinessException;
import com.ticketwar.backend.global.exception.CommonErrorCode;
import com.ticketwar.backend.payment.config.PaymentCheckoutProperties;
import com.ticketwar.backend.payment.dto.PaymentCheckoutCompleteRequestDto;
import com.ticketwar.backend.payment.dto.PaymentCheckoutCompleteResponseDto;
import com.ticketwar.backend.payment.dto.PaymentCheckoutOutcome;
import com.ticketwar.backend.payment.dto.PaymentCheckoutPrepareRequestDto;
import com.ticketwar.backend.payment.dto.PaymentCheckoutPrepareResponseDto;
import com.ticketwar.backend.payment.dto.PaymentCheckoutResultItemDto;
import com.ticketwar.backend.payment.dto.PaymentResultResponseDto;
import com.ticketwar.backend.payment.dto.PaymentWebhookEventType;
import com.ticketwar.backend.payment.entity.Payment;
import com.ticketwar.backend.payment.entity.PaymentMethodType;
import com.ticketwar.backend.payment.entity.PaymentProviderMetadata;
import com.ticketwar.backend.payment.entity.PaymentStatus;
import com.ticketwar.backend.payment.exception.PaymentErrorCode;
import com.ticketwar.backend.payment.provider.PaymentProviderAdapter;
import com.ticketwar.backend.payment.provider.PaymentProviderResolver;
import com.ticketwar.backend.payment.repository.PaymentRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.util.UriComponentsBuilder;

@Service
public class PaymentCheckoutService {

  private static final String CHECKOUT_TOKEN_VERSION = "v1";

  private final PaymentCheckoutProperties properties;
  private final PaymentRepository paymentRepository;
  private final PaymentCheckoutTokenCodec tokenCodec;
  private final PaymentCheckoutSessionStore sessionStore;
  private final PaymentService paymentService;
  private final PaymentProviderResolver paymentProviderResolver;
  private final Clock clock;

  public PaymentCheckoutService(
      PaymentCheckoutProperties properties,
      PaymentRepository paymentRepository,
      PaymentCheckoutTokenCodec tokenCodec,
      PaymentCheckoutSessionStore sessionStore,
      PaymentService paymentService,
      PaymentProviderResolver paymentProviderResolver,
      Clock clock) {
    this.properties = properties;
    this.paymentRepository = paymentRepository;
    this.tokenCodec = tokenCodec;
    this.sessionStore = sessionStore;
    this.paymentService = paymentService;
    this.paymentProviderResolver = paymentProviderResolver;
    this.clock = clock;
  }

  @Transactional(readOnly = true)
  public PaymentCheckoutPrepareResponseDto prepare(
      Long userId, PaymentCheckoutPrepareRequestDto request) {
    if (userId == null) {
      throw new BusinessException(CommonErrorCode.UNAUTHORIZED);
    }

    List<Payment> checkoutTargets =
        validateCheckoutTargets(userId, request.gameId(), request.paymentRequestIds());
    PaymentProviderAdapter providerAdapter =
        paymentProviderResolver.resolve(properties.getProvider());
    String provider = providerAdapter.providerCode();
    String paymentMethodType = normalizePaymentMethodType(request.paymentMethodType());
    String paymentMethodLabel = normalizeOptionalText(request.paymentMethodLabel());

    List<String> paymentRequestIds =
        checkoutTargets.stream().map(Payment::getPaymentRequestId).toList();
    int totalAmount = checkoutTargets.stream().mapToInt(Payment::getAmount).sum();
    long expiresAtEpochSeconds =
        Instant.now(clock).plusSeconds(properties.getTtlSeconds()).getEpochSecond();
    String jti = UUID.randomUUID().toString().replace("-", "");

    PaymentCheckoutTokenPayload payload =
        new PaymentCheckoutTokenPayload(
            jti,
            userId,
            request.gameId(),
            provider,
            paymentRequestIds,
            paymentMethodType,
            paymentMethodLabel,
            expiresAtEpochSeconds,
            CHECKOUT_TOKEN_VERSION);

    String checkoutToken = tokenCodec.encode(payload);
    sessionStore.registerSession(payload);

    return new PaymentCheckoutPrepareResponseDto(
        checkoutToken,
        OffsetDateTime.ofInstant(Instant.ofEpochSecond(expiresAtEpochSeconds), ZoneOffset.UTC),
        provider,
        providerAdapter.buildCheckoutUrl(
            properties,
            checkoutToken,
            request.gameId(),
            provider,
            paymentMethodType,
            paymentMethodLabel),
        buildCallbackUrl(checkoutToken, request.gameId(), provider),
        paymentRequestIds.size(),
        totalAmount);
  }

  public PaymentCheckoutCompleteResponseDto complete(
      Long userId, PaymentCheckoutCompleteRequestDto request) {
    if (userId == null) {
      throw new BusinessException(CommonErrorCode.UNAUTHORIZED);
    }
    if (request.checkoutToken() == null || request.checkoutToken().isBlank()) {
      throw new BusinessException(PaymentErrorCode.PAYMENT_CHECKOUT_INVALID_REQUEST);
    }

    PaymentCheckoutTokenPayload payload = tokenCodec.decodeAndValidate(request.checkoutToken());
    if (!payload.userId().equals(userId)) {
      throw new BusinessException(PaymentErrorCode.PAYMENT_NOT_OWNED);
    }
    if (request.provider() != null
        && !request.provider().isBlank()
        && !payload.provider().equalsIgnoreCase(request.provider().trim())) {
      throw new BusinessException(PaymentErrorCode.PAYMENT_CHECKOUT_INVALID_REQUEST);
    }

    PaymentProviderAdapter providerAdapter = paymentProviderResolver.resolve(payload.provider());
    if (!providerAdapter.acceptsClientResult()) {
      throw new BusinessException(PaymentErrorCode.PAYMENT_PROVIDER_CONFIRMATION_REQUIRED);
    }
    PaymentCheckoutOutcome outcome =
        providerAdapter.resolveOutcome(request.outcome(), request.providerStatus());
    String reason =
        providerAdapter.normalizeReason(outcome, request.reason(), request.providerTransactionId());
    String paymentMethodType = firstText(request.paymentMethodType(), payload.paymentMethodType());
    String paymentMethodLabel =
        firstText(request.paymentMethodLabel(), payload.paymentMethodLabel());
    PaymentProviderMetadata providerMetadata =
        PaymentProviderMetadata.fromCheckout(
            providerAdapter.providerCode(),
            request.providerTransactionId(),
            paymentMethodType,
            paymentMethodLabel,
            request.receiptNumber(),
            request.supplyAmount(),
            request.vatAmount(),
            request.cashReceiptRequested(),
            request.taxInvoiceRequested());

    sessionStore.consumeSession(payload);

    PaymentWebhookEventType eventType = mapEventType(outcome);

    List<PaymentCheckoutResultItemDto> items = new ArrayList<>();

    for (String paymentRequestId : payload.paymentRequestIds()) {
      try {
        PaymentService.WebhookApplyResult result =
            paymentService.applyWebhookEvent(paymentRequestId, eventType, reason, providerMetadata);
        PaymentResultResponseDto paymentResult = result.paymentResult();
        items.add(
            new PaymentCheckoutResultItemDto(
                paymentRequestId,
                result.seatId(),
                paymentResult.paymentStatus(),
                paymentResult.reservationStatus(),
                paymentResult.seatStatus(),
                result.applied(),
                result.ignoredReason()));
      } catch (BusinessException exception) {
        items.add(
            new PaymentCheckoutResultItemDto(
                paymentRequestId,
                null,
                null,
                null,
                null,
                false,
                exception.getErrorCode().getCode()));
      }
    }

    int appliedCount = (int) items.stream().filter(PaymentCheckoutResultItemDto::applied).count();
    boolean allApplied = appliedCount == items.size();

    return new PaymentCheckoutCompleteResponseDto(
        payload.gameId(), outcome.name(), allApplied, appliedCount, items);
  }

  private List<Payment> validateCheckoutTargets(
      Long userId, Long gameId, List<String> paymentRequestIds) {
    if (gameId == null || gameId <= 0 || paymentRequestIds == null || paymentRequestIds.isEmpty()) {
      throw new BusinessException(PaymentErrorCode.PAYMENT_CHECKOUT_INVALID_REQUEST);
    }

    List<String> uniqueIds = new ArrayList<>(new LinkedHashSet<>(paymentRequestIds));
    boolean hasBlankId = uniqueIds.stream().anyMatch(id -> id == null || id.isBlank());
    if (hasBlankId) {
      throw new BusinessException(PaymentErrorCode.PAYMENT_CHECKOUT_INVALID_REQUEST);
    }

    List<Payment> payments = paymentRepository.findByPaymentRequestIds(uniqueIds);
    if (payments.size() != uniqueIds.size()) {
      throw new BusinessException(PaymentErrorCode.PAYMENT_NOT_FOUND);
    }

    Map<String, Payment> paymentByRequestId =
        payments.stream()
            .collect(Collectors.toMap(Payment::getPaymentRequestId, Function.identity()));

    List<Payment> orderedPayments = new ArrayList<>();
    for (String paymentRequestId : uniqueIds) {
      Payment payment = paymentByRequestId.get(paymentRequestId);
      if (payment == null) {
        throw new BusinessException(PaymentErrorCode.PAYMENT_NOT_FOUND);
      }
      if (!payment.getReservation().getUserId().equals(userId)) {
        throw new BusinessException(PaymentErrorCode.PAYMENT_NOT_OWNED);
      }
      if (!payment.getReservation().getGame().getId().equals(gameId)) {
        throw new BusinessException(PaymentErrorCode.PAYMENT_CHECKOUT_INVALID_REQUEST);
      }
      if (payment.getStatus() != PaymentStatus.READY) {
        throw new BusinessException(PaymentErrorCode.PAYMENT_ALREADY_FINALIZED);
      }
      orderedPayments.add(payment);
    }

    return orderedPayments;
  }

  private PaymentWebhookEventType mapEventType(PaymentCheckoutOutcome outcome) {
    return switch (outcome) {
      case SUCCESS -> PaymentWebhookEventType.PAYMENT_SUCCEEDED;
      case FAIL -> PaymentWebhookEventType.PAYMENT_FAILED;
      case CANCEL -> PaymentWebhookEventType.PAYMENT_CANCELLED;
    };
  }

  private String buildCallbackUrl(String checkoutToken, Long gameId, String provider) {
    return UriComponentsBuilder.fromUriString(properties.getFrontendBaseUrl())
        .path(properties.getCallbackPath())
        .queryParam("token", checkoutToken)
        .queryParam("gameId", gameId)
        .queryParam("provider", provider)
        .toUriString();
  }

  private String normalizePaymentMethodType(String value) {
    if (value == null || value.isBlank()) {
      return null;
    }
    PaymentMethodType paymentMethodType = PaymentMethodType.from(value);
    if (paymentMethodType == PaymentMethodType.UNKNOWN
        && !"UNKNOWN".equalsIgnoreCase(value.trim())) {
      throw new BusinessException(PaymentErrorCode.PAYMENT_CHECKOUT_INVALID_REQUEST);
    }
    return paymentMethodType.name();
  }

  private String normalizeOptionalText(String value) {
    if (value == null || value.isBlank()) {
      return null;
    }
    return value.trim();
  }

  private String firstText(String primary, String fallback) {
    String normalizedPrimary = normalizeOptionalText(primary);
    return normalizedPrimary != null ? normalizedPrimary : normalizeOptionalText(fallback);
  }
}

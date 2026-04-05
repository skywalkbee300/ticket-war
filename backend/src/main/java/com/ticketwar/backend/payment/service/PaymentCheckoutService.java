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
import com.ticketwar.backend.payment.entity.PaymentStatus;
import com.ticketwar.backend.payment.exception.PaymentErrorCode;
import com.ticketwar.backend.payment.repository.PaymentRepository;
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

  public PaymentCheckoutService(
      PaymentCheckoutProperties properties,
      PaymentRepository paymentRepository,
      PaymentCheckoutTokenCodec tokenCodec,
      PaymentCheckoutSessionStore sessionStore,
      PaymentService paymentService) {
    this.properties = properties;
    this.paymentRepository = paymentRepository;
    this.tokenCodec = tokenCodec;
    this.sessionStore = sessionStore;
    this.paymentService = paymentService;
  }

  @Transactional(readOnly = true)
  public PaymentCheckoutPrepareResponseDto prepare(
      Long userId, PaymentCheckoutPrepareRequestDto request) {
    if (userId == null) {
      throw new BusinessException(CommonErrorCode.UNAUTHORIZED);
    }

    List<Payment> checkoutTargets =
        validateCheckoutTargets(userId, request.gameId(), request.paymentRequestIds());
    List<String> paymentRequestIds =
        checkoutTargets.stream().map(Payment::getPaymentRequestId).toList();
    int totalAmount = checkoutTargets.stream().mapToInt(Payment::getAmount).sum();
    long expiresAtEpochSeconds =
        Instant.now().plusSeconds(properties.getTtlSeconds()).getEpochSecond();
    String jti = UUID.randomUUID().toString().replace("-", "");

    PaymentCheckoutTokenPayload payload =
        new PaymentCheckoutTokenPayload(
            jti,
            userId,
            request.gameId(),
            paymentRequestIds,
            expiresAtEpochSeconds,
            CHECKOUT_TOKEN_VERSION);

    String checkoutToken = tokenCodec.encode(payload);
    sessionStore.registerSession(payload);

    return new PaymentCheckoutPrepareResponseDto(
        checkoutToken,
        OffsetDateTime.ofInstant(Instant.ofEpochSecond(expiresAtEpochSeconds), ZoneOffset.UTC),
        properties.getProvider(),
        buildCheckoutUrl(checkoutToken, request.gameId()),
        buildCallbackUrl(checkoutToken, request.gameId()),
        paymentRequestIds.size(),
        totalAmount);
  }

  public PaymentCheckoutCompleteResponseDto complete(
      Long userId, PaymentCheckoutCompleteRequestDto request) {
    if (userId == null) {
      throw new BusinessException(CommonErrorCode.UNAUTHORIZED);
    }

    PaymentCheckoutTokenPayload payload = tokenCodec.decodeAndValidate(request.checkoutToken());
    if (!payload.userId().equals(userId)) {
      throw new BusinessException(PaymentErrorCode.PAYMENT_NOT_OWNED);
    }
    sessionStore.consumeSession(payload);

    PaymentCheckoutOutcome outcome = PaymentCheckoutOutcome.from(request.outcome());
    PaymentWebhookEventType eventType = mapEventType(outcome);
    String reason = normalizeReason(outcome, request.reason());

    List<PaymentCheckoutResultItemDto> items = new ArrayList<>();

    for (String paymentRequestId : payload.paymentRequestIds()) {
      try {
        PaymentService.WebhookApplyResult result =
            paymentService.applyWebhookEvent(paymentRequestId, eventType, reason);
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

  private String normalizeReason(PaymentCheckoutOutcome outcome, String reason) {
    if (reason != null && !reason.isBlank()) {
      return reason.trim();
    }
    return switch (outcome) {
      case SUCCESS -> null;
      case FAIL -> "Checkout payment failed";
      case CANCEL -> "Checkout payment cancelled";
    };
  }

  private String buildCheckoutUrl(String checkoutToken, Long gameId) {
    return buildFrontendUrl(properties.getSandboxPath(), checkoutToken, gameId);
  }

  private String buildCallbackUrl(String checkoutToken, Long gameId) {
    return buildFrontendUrl(properties.getCallbackPath(), checkoutToken, gameId);
  }

  private String buildFrontendUrl(String path, String checkoutToken, Long gameId) {
    return UriComponentsBuilder.fromUriString(properties.getFrontendBaseUrl())
        .path(path)
        .queryParam("token", checkoutToken)
        .queryParam("gameId", gameId)
        .toUriString();
  }
}

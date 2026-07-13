package com.ticketwar.backend.payment.service;

import com.ticketwar.backend.admin.audit.service.AdminAuditLogService;
import com.ticketwar.backend.booking.entity.BookingChannel;
import com.ticketwar.backend.global.exception.BusinessException;
import com.ticketwar.backend.global.exception.CommonErrorCode;
import com.ticketwar.backend.integration.config.MsaRuntimeProperties;
import com.ticketwar.backend.integration.payment.PaymentResalePort;
import com.ticketwar.backend.integration.payment.PaymentReservationTransitionResult;
import com.ticketwar.backend.integration.payment.PaymentSeatEventPort;
import com.ticketwar.backend.integration.payment.PaymentTicketPort;
import com.ticketwar.backend.integration.payment.ReservationPaymentPort;
import com.ticketwar.backend.integration.paymentservice.ExternalPaymentOperationRequest;
import com.ticketwar.backend.integration.paymentservice.ExternalPaymentOperationResponse;
import com.ticketwar.backend.integration.paymentservice.ExternalPaymentProviderMetadataRequest;
import com.ticketwar.backend.integration.paymentservice.ExternalPaymentServiceClient;
import com.ticketwar.backend.integration.paymentservice.ExternalPaymentSnapshotUpsertRequest;
import com.ticketwar.backend.integration.paymentservice.ExternalPaymentWebhookRequest;
import com.ticketwar.backend.integration.paymentservice.ExternalPaymentWebhookResponse;
import com.ticketwar.backend.integration.reporting.OperationalMetricsPort;
import com.ticketwar.backend.payment.dto.PaymentBatchEntryRequestDto;
import com.ticketwar.backend.payment.dto.PaymentBatchEntryResponseDto;
import com.ticketwar.backend.payment.dto.PaymentBatchResultResponseDto;
import com.ticketwar.backend.payment.dto.PaymentEntryRequestDto;
import com.ticketwar.backend.payment.dto.PaymentEntryResponseDto;
import com.ticketwar.backend.payment.dto.PaymentReceiptResponseDto;
import com.ticketwar.backend.payment.dto.PaymentResultResponseDto;
import com.ticketwar.backend.payment.dto.PaymentWebhookEventType;
import com.ticketwar.backend.payment.dto.RefundablePaymentItemResponseDto;
import com.ticketwar.backend.payment.dto.RefundablePaymentListResponseDto;
import com.ticketwar.backend.payment.entity.Payment;
import com.ticketwar.backend.payment.entity.PaymentProviderMetadata;
import com.ticketwar.backend.payment.entity.PaymentStatus;
import com.ticketwar.backend.payment.event.service.PaymentDomainEventPublisher;
import com.ticketwar.backend.payment.exception.PaymentErrorCode;
import com.ticketwar.backend.payment.repository.PaymentRepository;
import com.ticketwar.backend.pricing.entity.TicketType;
import com.ticketwar.backend.realtime.dto.SeatEventType;
import com.ticketwar.backend.realtime.dto.SeatStatusEvent;
import com.ticketwar.backend.reporting.entity.SettlementStatus;
import com.ticketwar.backend.reporting.repository.GameSettlementRepository;
import com.ticketwar.backend.reservation.config.ReservationProperties;
import com.ticketwar.backend.reservation.entity.Reservation;
import com.ticketwar.backend.reservation.entity.ReservationStatus;
import com.ticketwar.backend.reservation.service.ReservationPolicyService;
import com.ticketwar.backend.reservation.service.ReservationPolicySnapshot;
import com.ticketwar.backend.reservation.service.ReservationService;
import com.ticketwar.backend.ticket.entity.TicketDeliveryMethod;
import jakarta.persistence.EntityManager;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestClientException;

@Service
public class PaymentService {

  private static final Logger log = LoggerFactory.getLogger(PaymentService.class);
  private static final String DEFAULT_FAIL_REASON = "Payment failed";
  private static final String DEFAULT_USER_CANCEL_REASON = "Payment cancelled by user";
  private static final String DEFAULT_ADMIN_CANCEL_REASON = "Payment cancelled by admin";
  private static final String DEFAULT_WEBHOOK_CANCEL_REASON = "Webhook payment cancelled";

  private final PaymentRepository paymentRepository;
  private final ReservationService reservationService;
  private final ReservationPolicyService reservationPolicyService;
  private final ReservationProperties reservationProperties;
  private final PaymentSeatEventPort seatEventPort;
  private final ReservationPaymentPort reservationPaymentPort;
  private final PaymentTicketPort paymentTicketPort;
  private final AdminAuditLogService adminAuditLogService;
  private final PaymentResalePort resalePort;
  private final GameSettlementRepository gameSettlementRepository;
  private final OperationalMetricsPort operationalMetricsPort;
  private final PaymentDomainEventPublisher paymentEventPublisher;
  private final ExternalPaymentServiceClient externalPaymentServiceClient;
  private final MsaRuntimeProperties msaRuntimeProperties;
  private final EntityManager entityManager;
  private final Clock clock;

  public PaymentService(
      PaymentRepository paymentRepository,
      ReservationService reservationService,
      ReservationPolicyService reservationPolicyService,
      ReservationProperties reservationProperties,
      PaymentSeatEventPort seatEventPort,
      ReservationPaymentPort reservationPaymentPort,
      PaymentTicketPort paymentTicketPort,
      AdminAuditLogService adminAuditLogService,
      PaymentResalePort resalePort,
      GameSettlementRepository gameSettlementRepository,
      OperationalMetricsPort operationalMetricsPort,
      PaymentDomainEventPublisher paymentEventPublisher,
      ExternalPaymentServiceClient externalPaymentServiceClient,
      MsaRuntimeProperties msaRuntimeProperties,
      EntityManager entityManager,
      Clock clock) {
    this.paymentRepository = paymentRepository;
    this.reservationService = reservationService;
    this.reservationPolicyService = reservationPolicyService;
    this.reservationProperties = reservationProperties;
    this.seatEventPort = seatEventPort;
    this.reservationPaymentPort = reservationPaymentPort;
    this.paymentTicketPort = paymentTicketPort;
    this.adminAuditLogService = adminAuditLogService;
    this.resalePort = resalePort;
    this.gameSettlementRepository = gameSettlementRepository;
    this.operationalMetricsPort = operationalMetricsPort;
    this.paymentEventPublisher = paymentEventPublisher;
    this.externalPaymentServiceClient = externalPaymentServiceClient;
    this.msaRuntimeProperties = msaRuntimeProperties;
    this.entityManager = entityManager;
    this.clock = clock;
  }

  @Transactional
  public PaymentEntryResponseDto entry(Long userId, PaymentEntryRequestDto request) {
    EntryResult result =
        entryInternal(
            userId,
            request.gameId(),
            request.seatId(),
            request.amount(),
            request.idempotencyKey(),
            request.ticketType(),
            request.promotionCode(),
            request.deliveryMethod());
    return toEntryResponse(result.payment());
  }

  @Transactional(noRollbackFor = BusinessException.class)
  public PaymentBatchEntryResponseDto entryBatch(Long userId, PaymentBatchEntryRequestDto request) {
    validateBatchEntryRequest(userId, request);

    List<Payment> entryPayments = new ArrayList<>();
    List<Payment> createdPayments = new ArrayList<>();

    try {
      for (var item : request.items()) {
        EntryResult result =
            entryInternal(
                userId,
                request.gameId(),
                item.seatId(),
                item.amount(),
                item.idempotencyKey(),
                item.ticketType(),
                item.promotionCode(),
                item.deliveryMethod());
        entryPayments.add(result.payment());
        if (result.createdNew()) {
          createdPayments.add(result.payment());
        }
      }
    } catch (BusinessException exception) {
      compensateCreatedPayments(
          createdPayments, "Batch entry failed: " + exception.getErrorCode().getCode());
      throw exception;
    }

    return new PaymentBatchEntryResponseDto(
        entryPayments.stream().map(this::toEntryResponse).toList());
  }

  @Transactional
  public PaymentEntryResponseDto entryFromResaleOffer(
      Long userId, Long offerId, String idempotencyKey) {
    EntryResult result = entryFromResaleOfferInternal(userId, offerId, idempotencyKey);
    return toEntryResponse(result.payment());
  }

  @Transactional
  public PaymentResultResponseDto success(Long userId, String paymentRequestId) {
    if (msaRuntimeProperties.isPaymentEnabled()) {
      return successViaExternal(userId, paymentRequestId, PaymentProviderMetadata.empty());
    }
    Payment payment =
        paymentRepository
            .findByPaymentRequestIdForUpdate(paymentRequestId)
            .orElseThrow(() -> new BusinessException(PaymentErrorCode.PAYMENT_NOT_FOUND));
    validateOwner(userId, payment);
    validateSuccessable(payment);

    if (payment.getStatus() != PaymentStatus.SUCCESS) {
      confirmPayment(payment);
    }
    return toResultResponse(payment);
  }

  @Transactional
  public PaymentBatchResultResponseDto successBatch(Long userId, List<String> paymentRequestIds) {
    if (msaRuntimeProperties.isPaymentEnabled()) {
      List<String> uniqueIds = normalizePaymentRequestIds(paymentRequestIds);
      validateExternalSuccessBatch(userId, uniqueIds);
      return new PaymentBatchResultResponseDto(
          uniqueIds.stream()
              .map(
                  paymentRequestId ->
                      successViaExternal(userId, paymentRequestId, PaymentProviderMetadata.empty()))
              .toList());
    }
    List<Payment> payments = findPaymentsForUpdate(paymentRequestIds);
    for (Payment payment : payments) {
      validateOwner(userId, payment);
      validateSuccessable(payment);
    }

    for (Payment payment : payments) {
      if (payment.getStatus() == PaymentStatus.SUCCESS) {
        continue;
      }
      confirmPayment(payment);
    }

    return new PaymentBatchResultResponseDto(
        payments.stream().map(this::toResultResponse).toList());
  }

  @Transactional
  public PaymentResultResponseDto fail(Long userId, String paymentRequestId, String reason) {
    if (msaRuntimeProperties.isPaymentEnabled()) {
      return failViaExternal(userId, paymentRequestId, reason);
    }
    Payment payment =
        paymentRepository
            .findByPaymentRequestIdForUpdate(paymentRequestId)
            .orElseThrow(() -> new BusinessException(PaymentErrorCode.PAYMENT_NOT_FOUND));
    validateOwner(userId, payment);

    failReadyPayment(payment, reason);
    return toResultResponse(payment);
  }

  @Transactional
  public PaymentBatchResultResponseDto failBatch(
      Long userId, List<String> paymentRequestIds, String reason) {
    if (msaRuntimeProperties.isPaymentEnabled()) {
      List<String> uniqueIds = normalizePaymentRequestIds(paymentRequestIds);
      validateExternalFailBatch(userId, uniqueIds);
      return new PaymentBatchResultResponseDto(
          uniqueIds.stream()
              .map(paymentRequestId -> failViaExternal(userId, paymentRequestId, reason))
              .toList());
    }
    List<Payment> payments = findPaymentsForUpdate(paymentRequestIds);
    for (Payment payment : payments) {
      validateOwner(userId, payment);
      if (payment.getStatus() == PaymentStatus.SUCCESS) {
        throw new BusinessException(PaymentErrorCode.PAYMENT_ALREADY_FINALIZED);
      }
    }

    for (Payment payment : payments) {
      failReadyPayment(payment, reason);
    }

    return new PaymentBatchResultResponseDto(
        payments.stream().map(this::toResultResponse).toList());
  }

  @Transactional
  public PaymentResultResponseDto cancel(Long userId, String paymentRequestId, String reason) {
    if (msaRuntimeProperties.isPaymentEnabled()) {
      return cancelViaExternal(
          userId,
          paymentRequestId,
          reason,
          true,
          userId,
          "USER",
          null,
          DEFAULT_USER_CANCEL_REASON,
          payment ->
              payment.getStatus() == PaymentStatus.SUCCESS
                  ? "USER_REFUND_REQUESTED"
                  : "USER_PAYMENT_CANCELLED");
    }
    Payment payment =
        paymentRepository
            .findByPaymentRequestIdForUpdate(paymentRequestId)
            .orElseThrow(() -> new BusinessException(PaymentErrorCode.PAYMENT_NOT_FOUND));
    validateOwner(userId, payment);
    cancelPaymentWithCompensation(
        payment,
        reason,
        true,
        userId,
        "USER",
        DEFAULT_USER_CANCEL_REASON,
        payment.getStatus() == PaymentStatus.SUCCESS
            ? "USER_REFUND_REQUESTED"
            : "USER_PAYMENT_CANCELLED");
    return toResultResponse(payment);
  }

  @Transactional
  public PaymentBatchResultResponseDto cancelBatch(
      Long userId, List<String> paymentRequestIds, String reason) {
    if (msaRuntimeProperties.isPaymentEnabled()) {
      List<String> uniqueIds = normalizePaymentRequestIds(paymentRequestIds);
      validateExternalCancelBatch(userId, uniqueIds, true);
      return new PaymentBatchResultResponseDto(
          uniqueIds.stream()
              .map(
                  paymentRequestId ->
                      cancelViaExternal(
                          userId,
                          paymentRequestId,
                          reason,
                          true,
                          userId,
                          "USER",
                          null,
                          DEFAULT_USER_CANCEL_REASON,
                          payment ->
                              payment.getStatus() == PaymentStatus.SUCCESS
                                  ? "USER_REFUND_REQUESTED"
                                  : "USER_PAYMENT_CANCELLED"))
              .toList());
    }
    List<Payment> payments = findPaymentsForUpdate(paymentRequestIds);
    for (Payment payment : payments) {
      validateOwner(userId, payment);
    }
    for (Payment payment : payments) {
      cancelPaymentWithCompensation(
          payment,
          reason,
          true,
          userId,
          "USER",
          DEFAULT_USER_CANCEL_REASON,
          payment.getStatus() == PaymentStatus.SUCCESS
              ? "USER_REFUND_REQUESTED"
              : "USER_PAYMENT_CANCELLED");
    }
    return new PaymentBatchResultResponseDto(
        payments.stream().map(this::toResultResponse).toList());
  }

  @Transactional
  public PaymentResultResponseDto cancelByAdmin(
      Long adminId, String paymentRequestId, String reason) {
    return cancelByAdmin(adminId, "PAYMENT_ADMIN", paymentRequestId, reason);
  }

  @Transactional
  public PaymentResultResponseDto cancelByAdmin(
      Long adminId, String actorRole, String paymentRequestId, String reason) {
    if (adminId == null) {
      throw new BusinessException(CommonErrorCode.UNAUTHORIZED);
    }
    String adminReason = validateAndNormalizeAdminReason(reason);
    if (msaRuntimeProperties.isPaymentEnabled()) {
      return cancelViaExternal(
          null,
          paymentRequestId,
          adminReason,
          false,
          adminId,
          "ADMIN",
          actorRole,
          DEFAULT_ADMIN_CANCEL_REASON,
          payment ->
              payment.getStatus() == PaymentStatus.SUCCESS
                  ? "ADMIN_REFUND_COMPENSATION"
                  : "ADMIN_PAYMENT_CANCELLED");
    }
    Payment payment =
        paymentRepository
            .findByPaymentRequestIdForUpdate(paymentRequestId)
            .orElseThrow(() -> new BusinessException(PaymentErrorCode.PAYMENT_NOT_FOUND));
    cancelPaymentWithCompensation(
        payment,
        adminReason,
        false,
        adminId,
        "ADMIN",
        actorRole,
        DEFAULT_ADMIN_CANCEL_REASON,
        payment.getStatus() == PaymentStatus.SUCCESS
            ? "ADMIN_REFUND_COMPENSATION"
            : "ADMIN_PAYMENT_CANCELLED");
    return toResultResponse(payment);
  }

  @Transactional
  public PaymentBatchResultResponseDto cancelBatchByAdmin(
      Long adminId, List<String> paymentRequestIds, String reason) {
    return cancelBatchByAdmin(adminId, "PAYMENT_ADMIN", paymentRequestIds, reason);
  }

  @Transactional
  public PaymentBatchResultResponseDto cancelBatchByAdmin(
      Long adminId, String actorRole, List<String> paymentRequestIds, String reason) {
    if (adminId == null) {
      throw new BusinessException(CommonErrorCode.UNAUTHORIZED);
    }
    String adminReason = validateAndNormalizeAdminReason(reason);
    if (msaRuntimeProperties.isPaymentEnabled()) {
      List<String> uniqueIds = normalizePaymentRequestIds(paymentRequestIds);
      validateExternalCancelBatch(null, uniqueIds, false);
      return new PaymentBatchResultResponseDto(
          uniqueIds.stream()
              .map(
                  paymentRequestId ->
                      cancelViaExternal(
                          null,
                          paymentRequestId,
                          adminReason,
                          false,
                          adminId,
                          "ADMIN",
                          actorRole,
                          DEFAULT_ADMIN_CANCEL_REASON,
                          payment ->
                              payment.getStatus() == PaymentStatus.SUCCESS
                                  ? "ADMIN_REFUND_COMPENSATION"
                                  : "ADMIN_PAYMENT_CANCELLED"))
              .toList());
    }
    List<Payment> payments = findPaymentsForUpdate(paymentRequestIds);
    for (Payment payment : payments) {
      cancelPaymentWithCompensation(
          payment,
          adminReason,
          false,
          adminId,
          "ADMIN",
          actorRole,
          DEFAULT_ADMIN_CANCEL_REASON,
          payment.getStatus() == PaymentStatus.SUCCESS
              ? "ADMIN_REFUND_COMPENSATION"
              : "ADMIN_PAYMENT_CANCELLED");
    }
    return new PaymentBatchResultResponseDto(
        payments.stream().map(this::toResultResponse).toList());
  }

  @Transactional
  public WebhookApplyResult applyWebhookEvent(
      String paymentRequestId, PaymentWebhookEventType eventType, String reason) {
    return applyWebhookEvent(paymentRequestId, eventType, reason, PaymentProviderMetadata.empty());
  }

  @Transactional
  public WebhookApplyResult applyWebhookEvent(
      String paymentRequestId,
      PaymentWebhookEventType eventType,
      String reason,
      PaymentProviderMetadata providerMetadata) {
    if (msaRuntimeProperties.isPaymentEnabled()) {
      return applyWebhookEventViaExternal(paymentRequestId, eventType, reason, providerMetadata);
    }
    Payment payment =
        paymentRepository
            .findByPaymentRequestIdForUpdate(paymentRequestId)
            .orElseThrow(() -> new BusinessException(PaymentErrorCode.PAYMENT_NOT_FOUND));

    return switch (eventType) {
      case PAYMENT_SUCCEEDED -> applyWebhookSucceeded(payment, providerMetadata);
      case PAYMENT_FAILED -> applyWebhookFailed(payment, reason, providerMetadata);
      case PAYMENT_CANCELLED -> applyWebhookCancelled(payment, reason, providerMetadata);
    };
  }

  @Transactional(readOnly = true)
  public WebhookApplyResult getWebhookSnapshot(String paymentRequestId, String ignoredReason) {
    Payment payment =
        paymentRepository
            .findByPaymentRequestId(paymentRequestId)
            .orElseThrow(() -> new BusinessException(PaymentErrorCode.PAYMENT_NOT_FOUND));
    return toWebhookResult(payment, false, ignoredReason);
  }

  @Transactional(readOnly = true)
  public RefundablePaymentListResponseDto getRefundablePayments(Long userId, Long gameId) {
    if (userId == null) {
      throw new BusinessException(CommonErrorCode.UNAUTHORIZED);
    }

    List<Payment> candidates = paymentRepository.findRefundableCandidates(userId, gameId);
    OffsetDateTime now = now();
    Map<Long, ReservationPolicySnapshot> policyByGameId = new HashMap<>();

    List<RefundablePaymentItemResponseDto> refundablePayments =
        candidates.stream()
            .map(
                payment -> {
                  Reservation reservation = payment.getReservation();
                  ReservationPolicySnapshot policy =
                      policyByGameId.computeIfAbsent(
                          reservation.getGame().getId(),
                          ignored ->
                              reservationPolicyService.resolveForGame(reservation.getGame()));
                  OffsetDateTime deadline =
                      reservation
                          .getGame()
                          .getStartsAt()
                          .minusMinutes(policy.cancellationDeadlineMinutesBeforeGame());
                  if (!now.isBefore(deadline)) {
                    return null;
                  }
                  return new RefundablePaymentItemResponseDto(
                      payment.getPaymentRequestId(),
                      reservation.getGame().getId(),
                      reservation.getSeat().getId(),
                      deadline,
                      payment.getRespondedAt());
                })
            .filter(item -> item != null)
            .toList();

    return new RefundablePaymentListResponseDto(refundablePayments);
  }

  @Transactional(readOnly = true)
  public void syncGamePaymentSnapshots(Long gameId) {
    if (!msaRuntimeProperties.isPaymentEnabled() || gameId == null) {
      return;
    }
    paymentRepository
        .findOpsReportPayments(List.of(gameId), List.of(PaymentStatus.values()))
        .forEach(this::syncExternalPaymentSnapshot);
  }

  @Transactional(readOnly = true)
  public PaymentReceiptResponseDto getReceipt(Long userId, String paymentRequestId) {
    Payment payment =
        paymentRepository
            .findByPaymentRequestId(paymentRequestId)
            .orElseThrow(() -> new BusinessException(PaymentErrorCode.PAYMENT_NOT_FOUND));
    validateOwner(userId, payment);
    Reservation reservation = payment.getReservation();
    return new PaymentReceiptResponseDto(
        payment.getPaymentRequestId(),
        payment.getStatus().name(),
        payment.getReceiptNumber(),
        payment.getProviderCode(),
        payment.getProviderTransactionId(),
        payment.getPaymentMethodType().name(),
        payment.getPaymentMethodLabel(),
        payment.getAmount(),
        payment.getSupplyAmount(),
        payment.getVatAmount(),
        payment.isCashReceiptRequested(),
        payment.isTaxInvoiceRequested(),
        reservation.getGame().getId(),
        reservation.getId(),
        reservation.getSeat().getId(),
        payment.getRequestedAt(),
        payment.getRespondedAt());
  }

  private EntryResult entryInternal(
      Long userId,
      Long gameId,
      Long seatId,
      Integer amount,
      String idempotencyKey,
      TicketType ticketType,
      String promotionCode,
      TicketDeliveryMethod deliveryMethod) {
    if (userId == null) {
      throw new BusinessException(CommonErrorCode.UNAUTHORIZED);
    }

    Payment idempotentPayment = paymentRepository.findByIdempotencyKey(idempotencyKey).orElse(null);
    if (idempotentPayment != null) {
      validateOwner(userId, idempotentPayment);
      syncExternalPaymentSnapshotWhenEnabled(idempotentPayment);
      return new EntryResult(idempotentPayment, false);
    }

    Reservation reservation =
        reservationService.holdForPayment(
            userId, gameId, seatId, amount, ticketType, promotionCode, deliveryMethod);
    String paymentRequestId = "pay_" + UUID.randomUUID().toString().replace("-", "");

    Payment payment =
        new Payment(reservation, paymentRequestId, idempotencyKey, reservation.getPriceSnapshot());

    Payment saved = paymentRepository.save(payment);
    syncExternalPaymentSnapshotWhenEnabled(saved);
    log.info(
        "Payment entry created: userId={}, paymentRequestId={}, reservationId={}, seatId={}, traceId={}",
        userId,
        saved.getPaymentRequestId(),
        reservation.getId(),
        reservation.getSeat().getId(),
        MDC.get("traceId"));
    return new EntryResult(saved, true);
  }

  private EntryResult entryFromResaleOfferInternal(
      Long userId, Long offerId, String idempotencyKey) {
    if (userId == null) {
      throw new BusinessException(CommonErrorCode.UNAUTHORIZED);
    }

    Payment idempotentPayment = paymentRepository.findByIdempotencyKey(idempotencyKey).orElse(null);
    if (idempotentPayment != null) {
      validateOwner(userId, idempotentPayment);
      syncExternalPaymentSnapshotWhenEnabled(idempotentPayment);
      return new EntryResult(idempotentPayment, false);
    }

    Reservation reservation;
    try {
      reservation =
          resalePort.acceptOfferForPayment(userId, offerId, resolveCheckoutExpiresAt(now()));
    } catch (BusinessException exception) {
      if (resalePort.isOfferExpired(exception)) {
        resalePort.expireOfferForAcceptanceAttempt(userId, offerId);
      }
      throw exception;
    }
    String paymentRequestId = "pay_" + UUID.randomUUID().toString().replace("-", "");
    Payment payment =
        new Payment(reservation, paymentRequestId, idempotencyKey, reservation.getPriceSnapshot());
    Payment saved = paymentRepository.save(payment);
    syncExternalPaymentSnapshotWhenEnabled(saved);
    log.info(
        "Resale payment entry created: userId={}, offerId={}, paymentRequestId={}, reservationId={}, seatId={}, traceId={}",
        userId,
        offerId,
        saved.getPaymentRequestId(),
        reservation.getId(),
        reservation.getSeat().getId(),
        MDC.get("traceId"));
    return new EntryResult(saved, true);
  }

  private OffsetDateTime resolveCheckoutExpiresAt(OffsetDateTime now) {
    long checkoutGraceSeconds = Math.max(1, reservationProperties.getCheckoutGraceSeconds());
    return now.plusSeconds(checkoutGraceSeconds);
  }

  private PaymentResultResponseDto successViaExternal(
      Long userId, String paymentRequestId, PaymentProviderMetadata providerMetadata) {
    Payment payment = findPayment(paymentRequestId);
    validateOwner(userId, payment);
    if (payment.getStatus() == PaymentStatus.SUCCESS) {
      return toResultResponse(completeExternalPaymentSuccessDownstream(payment, false));
    }
    validateSuccessable(payment);

    ExternalPaymentOperationResponse response =
        callExternalPaymentSuccess(payment, providerMetadata);
    mirrorExternalPaymentState(payment, response.status(), null, providerMetadata);
    Payment updatedPayment = reloadPayment(paymentRequestId);
    if (updatedPayment.getStatus() == PaymentStatus.SUCCESS) {
      updatedPayment = completeExternalPaymentSuccessDownstream(updatedPayment, response.applied());
    }
    return toResultResponse(updatedPayment);
  }

  private PaymentResultResponseDto failViaExternal(
      Long userId, String paymentRequestId, String reason) {
    Payment payment = findPayment(paymentRequestId);
    validateOwner(userId, payment);
    if (payment.getStatus() == PaymentStatus.SUCCESS) {
      throw new BusinessException(PaymentErrorCode.PAYMENT_ALREADY_FINALIZED);
    }
    if (payment.getStatus() == PaymentStatus.FAILED
        || payment.getStatus() == PaymentStatus.CANCELLED) {
      return toResultResponse(payment);
    }

    ExternalPaymentOperationResponse response = callExternalPaymentFailure(payment, reason);
    mirrorExternalPaymentState(payment, response.status(), reason, null);
    Payment updatedPayment = reloadPayment(paymentRequestId);
    if (updatedPayment.getStatus() == PaymentStatus.FAILED) {
      PaymentReservationTransitionResult transition =
          reservationPaymentPort.failForPaymentFailure(updatedPayment);
      boolean resaleOfferIssued = releaseResaleOfferIfPaymentAbandoned(updatedPayment);
      if (resaleOfferIssued) {
        transition = reservationPaymentPort.snapshot(updatedPayment);
      }
      operationalMetricsPort.paymentFailed();
      publishSeatStatusEvent(
          updatedPayment,
          transition,
          resaleOfferIssued ? SeatEventType.SEAT_HELD : SeatEventType.PAYMENT_FAILED);
      updatedPayment = reloadPayment(paymentRequestId);
    }
    return toResultResponse(updatedPayment);
  }

  private PaymentResultResponseDto cancelViaExternal(
      Long userId,
      String paymentRequestId,
      String reason,
      boolean enforceRefundDeadline,
      Long actorId,
      String actorType,
      String actorRole,
      String defaultReason,
      Function<Payment, String> actionResolver) {
    Payment payment = findPayment(paymentRequestId);
    if (userId != null) {
      validateOwner(userId, payment);
    }
    if (payment.getStatus() == PaymentStatus.CANCELLED
        || payment.getStatus() == PaymentStatus.FAILED
        || payment.getStatus() == PaymentStatus.TIMEOUT) {
      return toResultResponse(payment);
    }
    validateCancellablePayment(payment);
    validateSettlementOpen(payment.getReservation());
    if (enforceRefundDeadline && payment.getStatus() == PaymentStatus.SUCCESS) {
      validateRefundDeadline(payment.getReservation());
    }

    PaymentStatus previousStatus = payment.getStatus();
    String normalizedReason = normalizeCancelReason(reason, defaultReason);
    ExternalPaymentOperationResponse response =
        callExternalPaymentCancellation(payment, normalizedReason, previousStatus);
    mirrorExternalPaymentState(payment, response.status(), normalizedReason, null);
    Payment updatedPayment = reloadPayment(paymentRequestId);
    if (updatedPayment.getStatus() == PaymentStatus.CANCELLED) {
      PaymentReservationTransitionResult transition =
          reservationPaymentPort.cancelForPaymentCancellation(updatedPayment);
      boolean resaleOfferIssued = false;
      if (previousStatus != PaymentStatus.SUCCESS) {
        resaleOfferIssued = releaseResaleOfferIfPaymentAbandoned(updatedPayment);
        if (resaleOfferIssued) {
          transition = reservationPaymentPort.snapshot(updatedPayment);
        }
      }
      operationalMetricsPort.paymentCancelled();
      publishSeatStatusEvent(
          updatedPayment,
          transition,
          resaleOfferIssued ? SeatEventType.SEAT_HELD : SeatEventType.SEAT_RELEASED);
      recordPaymentAudit(
          updatedPayment,
          transition,
          actorId,
          actorType,
          actorRole,
          normalizedReason,
          actionResolver.apply(payment));
      updatedPayment = reloadPayment(paymentRequestId);
    }
    return toResultResponse(updatedPayment);
  }

  private WebhookApplyResult applyWebhookEventViaExternal(
      String paymentRequestId,
      PaymentWebhookEventType eventType,
      String reason,
      PaymentProviderMetadata providerMetadata) {
    Payment beforePayment = findPayment(paymentRequestId);
    PaymentStatus previousStatus = beforePayment.getStatus();
    ExternalPaymentWebhookResponse response =
        callExternalPaymentWebhook(beforePayment, eventType, reason, providerMetadata);
    mirrorExternalPaymentState(beforePayment, response.paymentStatus(), reason, providerMetadata);
    Payment updatedPayment = reloadPayment(paymentRequestId);

    if (updatedPayment.getStatus() == PaymentStatus.SUCCESS
        && eventType == PaymentWebhookEventType.PAYMENT_SUCCEEDED) {
      updatedPayment = completeExternalPaymentSuccessDownstream(updatedPayment, response.applied());
    } else if (response.applied()
        && updatedPayment.getStatus() == PaymentStatus.FAILED
        && previousStatus != PaymentStatus.FAILED
        && eventType == PaymentWebhookEventType.PAYMENT_FAILED) {
      PaymentReservationTransitionResult transition =
          reservationPaymentPort.failForPaymentFailure(updatedPayment);
      boolean resaleOfferIssued = releaseResaleOfferIfPaymentAbandoned(updatedPayment);
      if (resaleOfferIssued) {
        transition = reservationPaymentPort.snapshot(updatedPayment);
      }
      operationalMetricsPort.paymentFailed();
      publishSeatStatusEvent(
          updatedPayment,
          transition,
          resaleOfferIssued ? SeatEventType.SEAT_HELD : SeatEventType.PAYMENT_FAILED);
    } else if (response.applied()
        && updatedPayment.getStatus() == PaymentStatus.CANCELLED
        && previousStatus != PaymentStatus.CANCELLED
        && eventType == PaymentWebhookEventType.PAYMENT_CANCELLED) {
      PaymentReservationTransitionResult transition =
          reservationPaymentPort.cancelForPaymentCancellation(updatedPayment);
      operationalMetricsPort.paymentCancelled();
      publishSeatStatusEvent(updatedPayment, transition, SeatEventType.SEAT_RELEASED);
    }

    updatedPayment = reloadPayment(paymentRequestId);
    return toWebhookResult(
        updatedPayment, response.applied(), resolveWebhookIgnoredReason(response));
  }

  private Payment completeExternalPaymentSuccessDownstream(
      Payment payment, boolean recordSuccessMetric) {
    PaymentReservationTransitionResult transition = null;
    if (payment.getReservation().getStatus() != ReservationStatus.CONFIRMED) {
      transition = reservationPaymentPort.confirmForPaymentSuccess(payment);
    }
    paymentTicketPort.issueForPaymentSuccess(payment);

    if (recordSuccessMetric) {
      operationalMetricsPort.paymentSucceeded();
    }
    if (transition != null) {
      publishSeatStatusEvent(payment, transition, SeatEventType.RESERVATION_CONFIRMED);
      log.info(
          "MSA payment success downstream completed: paymentRequestId={}, reservationId={}, seatId={}, traceId={}",
          payment.getPaymentRequestId(),
          transition.reservationId(),
          transition.seatId(),
          MDC.get("traceId"));
    }
    return reloadPayment(payment.getPaymentRequestId());
  }

  private void confirmPayment(Payment payment) {
    payment.markSuccess();
    operationalMetricsPort.paymentSucceeded();
    PaymentReservationTransitionResult transition =
        reservationPaymentPort.confirmForPaymentSuccess(payment);
    paymentEventPublisher.publishPaymentSucceeded(payment, MDC.get("traceId"));
    log.info(
        "Reservation confirmed: paymentRequestId={}, reservationId={}, seatId={}, traceId={}",
        payment.getPaymentRequestId(),
        transition.reservationId(),
        transition.seatId(),
        MDC.get("traceId"));
    seatEventPort.publish(
        new SeatStatusEvent(
            SeatEventType.RESERVATION_CONFIRMED,
            null,
            transition.gameId(),
            transition.seatId(),
            transition.seatStatus(),
            transition.reservationStatus(),
            payment.getStatus().name(),
            transition.userId(),
            transition.holdExpiresAt(),
            now()));
  }

  private ExternalPaymentOperationResponse callExternalPaymentSuccess(
      Payment payment, PaymentProviderMetadata providerMetadata) {
    try {
      syncExternalPaymentSnapshot(payment);
      ExternalPaymentOperationResponse response =
          externalPaymentServiceClient.succeed(
              payment.getPaymentRequestId(),
              new ExternalPaymentOperationRequest(
                  eventId("payment-succeeded"),
                  null,
                  toExternalProviderMetadata(providerMetadata)));
      return requireExternalResponse(response, "payment-service success returned empty response");
    } catch (RestClientException exception) {
      throw upstreamUnavailable("payment-service success failed", exception);
    }
  }

  private ExternalPaymentOperationResponse callExternalPaymentFailure(
      Payment payment, String reason) {
    try {
      syncExternalPaymentSnapshot(payment);
      return requireExternalResponse(
          externalPaymentServiceClient.fail(
              payment.getPaymentRequestId(),
              new ExternalPaymentOperationRequest(
                  eventId("payment-failed"),
                  reason == null || reason.isBlank() ? DEFAULT_FAIL_REASON : reason,
                  null)),
          "payment-service failure returned empty response");
    } catch (RestClientException exception) {
      throw upstreamUnavailable("payment-service failure transition failed", exception);
    }
  }

  private ExternalPaymentOperationResponse callExternalPaymentCancellation(
      Payment payment, String reason, PaymentStatus previousStatus) {
    try {
      syncExternalPaymentSnapshot(payment);
      var request =
          new ExternalPaymentOperationRequest(
              eventId(
                  previousStatus == PaymentStatus.SUCCESS ? "payment-refund" : "payment-cancel"),
              reason,
              null);
      if (previousStatus == PaymentStatus.SUCCESS) {
        return requireExternalResponse(
            externalPaymentServiceClient.refund(payment.getPaymentRequestId(), request),
            "payment-service refund returned empty response");
      }
      return requireExternalResponse(
          externalPaymentServiceClient.cancel(payment.getPaymentRequestId(), request),
          "payment-service cancellation returned empty response");
    } catch (RestClientException exception) {
      throw upstreamUnavailable("payment-service cancellation transition failed", exception);
    }
  }

  private ExternalPaymentWebhookResponse callExternalPaymentWebhook(
      Payment payment,
      PaymentWebhookEventType eventType,
      String reason,
      PaymentProviderMetadata providerMetadata) {
    try {
      syncExternalPaymentSnapshot(payment);
      ExternalPaymentWebhookResponse response =
          externalPaymentServiceClient.handleWebhook(
              new ExternalPaymentWebhookRequest(
                  eventId("payment-webhook"),
                  payment.getPaymentRequestId(),
                  eventType.name(),
                  reason,
                  toExternalProviderMetadata(providerMetadata)));
      return requireExternalResponse(response, "payment-service webhook returned empty response");
    } catch (RestClientException exception) {
      throw upstreamUnavailable("payment-service webhook transition failed", exception);
    }
  }

  private void syncExternalPaymentSnapshot(Payment payment) {
    requireExternalResponse(
        externalPaymentServiceClient.syncSnapshot(
            new ExternalPaymentSnapshotUpsertRequest(
                payment.getId(),
                payment.getPaymentRequestId(),
                payment.getReservation().getId(),
                payment.getGameId(),
                payment.getSeatId(),
                payment.getUserId(),
                payment.getAmount(),
                payment.getStatus().name(),
                payment.getFailReason(),
                payment.getProviderCode(),
                payment.getProviderTransactionId(),
                payment.getPaymentMethodType().name(),
                payment.getPaymentMethodLabel(),
                payment.getReceiptNumber(),
                payment.getSupplyAmount(),
                payment.getVatAmount(),
                payment.isCashReceiptRequested(),
                payment.isTaxInvoiceRequested(),
                payment.getBookingChannel().name(),
                payment.getBookingAudienceType().name(),
                resolveRefundableUntil(payment.getReservation()),
                isSettlementClosed(payment.getGameId()),
                payment.getRequestedAt(),
                payment.getRespondedAt())),
        "payment-service snapshot sync returned empty response");
  }

  private void syncExternalPaymentSnapshotWhenEnabled(Payment payment) {
    if (msaRuntimeProperties.isPaymentEnabled()) {
      syncExternalPaymentSnapshot(payment);
    }
  }

  private OffsetDateTime resolveRefundableUntil(Reservation reservation) {
    ReservationPolicySnapshot policy =
        reservationPolicyService.resolveForGame(reservation.getGame());
    return reservation
        .getGame()
        .getStartsAt()
        .minusMinutes(policy.cancellationDeadlineMinutesBeforeGame());
  }

  private boolean isSettlementClosed(Long gameId) {
    return gameSettlementRepository
        .findByGameId(gameId)
        .map(settlement -> settlement.getStatus() == SettlementStatus.CLOSED)
        .orElse(false);
  }

  private void mirrorExternalPaymentState(
      Payment payment, String status, String reason, PaymentProviderMetadata providerMetadata) {
    if (status == null || status.isBlank()) {
      return;
    }
    switch (PaymentStatus.valueOf(status.trim().toUpperCase())) {
      case SUCCESS -> {
        payment.applyProviderMetadata(providerMetadata);
        payment.markSuccess();
      }
      case FAILED ->
          payment.markFailed(reason == null || reason.isBlank() ? DEFAULT_FAIL_REASON : reason);
      case CANCELLED, TIMEOUT -> payment.markCancelled(reason);
      case READY -> {
        // No local projection transition is needed.
      }
    }
  }

  private String resolveWebhookIgnoredReason(ExternalPaymentWebhookResponse response) {
    if (response.applied()) {
      return null;
    }
    if (response.ignoredReason() != null && !response.ignoredReason().isBlank()) {
      return response.ignoredReason();
    }
    return response.duplicate() ? "DUPLICATE_EVENT" : "IGNORED_BY_PAYMENT_SERVICE";
  }

  private ExternalPaymentProviderMetadataRequest toExternalProviderMetadata(
      PaymentProviderMetadata providerMetadata) {
    if (providerMetadata == null || !providerMetadata.hasProviderPayload()) {
      return null;
    }
    return new ExternalPaymentProviderMetadataRequest(
        providerMetadata.providerCode(),
        providerMetadata.providerTransactionId(),
        providerMetadata.paymentMethodType() == null
            ? null
            : providerMetadata.paymentMethodType().name(),
        providerMetadata.paymentMethodLabel(),
        providerMetadata.receiptNumber(),
        providerMetadata.supplyAmount(),
        providerMetadata.vatAmount(),
        providerMetadata.cashReceiptRequested(),
        providerMetadata.taxInvoiceRequested());
  }

  private void validateSuccessable(Payment payment) {
    if (payment.getStatus() == PaymentStatus.SUCCESS) {
      return;
    }
    if (payment.getStatus() != PaymentStatus.READY) {
      throw new BusinessException(PaymentErrorCode.PAYMENT_ALREADY_FINALIZED);
    }

    if (reservationPaymentPort.isHoldExpired(payment, now())) {
      reservationPaymentPort.expireForPaymentHoldExpired(payment);
      payment.markCancelled("Hold expired before payment success");
      boolean resaleOfferIssued = releaseResaleOfferIfPaymentAbandoned(payment);
      PaymentReservationTransitionResult transition = reservationPaymentPort.snapshot(payment);
      seatEventPort.publish(
          new SeatStatusEvent(
              resaleOfferIssued ? SeatEventType.SEAT_HELD : SeatEventType.SEAT_HOLD_EXPIRED,
              null,
              transition.gameId(),
              transition.seatId(),
              transition.seatStatus(),
              transition.reservationStatus(),
              payment.getStatus().name(),
              transition.userId(),
              transition.holdExpiresAt(),
              now()));
      throw new BusinessException(PaymentErrorCode.PAYMENT_HOLD_EXPIRED);
    }

    if (!reservationPaymentPort.isSeatHeldForPayment(payment)) {
      throw new BusinessException(PaymentErrorCode.PAYMENT_INVALID_STATE);
    }
  }

  private WebhookApplyResult applyWebhookSucceeded(
      Payment payment, PaymentProviderMetadata providerMetadata) {
    if (payment.getStatus() == PaymentStatus.SUCCESS) {
      payment.applyProviderMetadata(providerMetadata);
      return toWebhookResult(payment, false, "ALREADY_SUCCESS");
    }
    if (isFinalizedStatus(payment.getStatus())) {
      return toWebhookResult(payment, false, "FINALIZED_" + payment.getStatus().name());
    }
    if (payment.getStatus() != PaymentStatus.READY) {
      return toWebhookResult(payment, false, "UNSUPPORTED_FROM_" + payment.getStatus().name());
    }

    try {
      validateSuccessable(payment);
      payment.applyProviderMetadata(providerMetadata);
      confirmPayment(payment);
      return toWebhookResult(payment, true, null);
    } catch (BusinessException exception) {
      if (exception.getErrorCode() == PaymentErrorCode.PAYMENT_HOLD_EXPIRED
          || exception.getErrorCode() == PaymentErrorCode.PAYMENT_INVALID_STATE
          || exception.getErrorCode() == PaymentErrorCode.PAYMENT_ALREADY_FINALIZED) {
        return toWebhookResult(payment, false, exception.getErrorCode().getCode());
      }
      throw exception;
    }
  }

  private void failReadyPayment(Payment payment, String reason) {
    if (payment.getStatus() == PaymentStatus.SUCCESS) {
      throw new BusinessException(PaymentErrorCode.PAYMENT_ALREADY_FINALIZED);
    }

    if (payment.getStatus() == PaymentStatus.FAILED
        || payment.getStatus() == PaymentStatus.CANCELLED) {
      return;
    }

    payment.markFailed(reason == null || reason.isBlank() ? DEFAULT_FAIL_REASON : reason);
    operationalMetricsPort.paymentFailed();
    reservationPaymentPort.failForPaymentFailure(payment);
    boolean resaleOfferIssued = releaseResaleOfferIfPaymentAbandoned(payment);
    PaymentReservationTransitionResult transition = reservationPaymentPort.snapshot(payment);
    paymentEventPublisher.publishPaymentFailed(
        payment, payment.getFailReason(), MDC.get("traceId"));

    log.info(
        "Reservation released by payment failure: paymentRequestId={}, reservationId={}, seatId={}, reason={}, traceId={}",
        payment.getPaymentRequestId(),
        transition.reservationId(),
        transition.seatId(),
        payment.getFailReason(),
        MDC.get("traceId"));
    seatEventPort.publish(
        new SeatStatusEvent(
            resaleOfferIssued ? SeatEventType.SEAT_HELD : SeatEventType.PAYMENT_FAILED,
            null,
            transition.gameId(),
            transition.seatId(),
            transition.seatStatus(),
            transition.reservationStatus(),
            payment.getStatus().name(),
            transition.userId(),
            transition.holdExpiresAt(),
            now()));
  }

  private WebhookApplyResult applyWebhookFailed(
      Payment payment, String reason, PaymentProviderMetadata providerMetadata) {
    if (payment.getStatus() == PaymentStatus.SUCCESS) {
      return toWebhookResult(payment, false, "ALREADY_SUCCESS");
    }
    if (isFinalizedStatus(payment.getStatus())) {
      return toWebhookResult(payment, false, "FINALIZED_" + payment.getStatus().name());
    }
    if (payment.getStatus() != PaymentStatus.READY) {
      return toWebhookResult(payment, false, "UNSUPPORTED_FROM_" + payment.getStatus().name());
    }

    payment.applyProviderMetadata(providerMetadata);
    failReadyPayment(
        payment, reason == null || reason.isBlank() ? "Webhook payment failed" : reason);
    return toWebhookResult(payment, true, null);
  }

  private WebhookApplyResult applyWebhookCancelled(
      Payment payment, String reason, PaymentProviderMetadata providerMetadata) {
    if (payment.getStatus() == PaymentStatus.CANCELLED) {
      return toWebhookResult(payment, false, "ALREADY_CANCELLED");
    }
    if (payment.getStatus() == PaymentStatus.FAILED
        || payment.getStatus() == PaymentStatus.TIMEOUT) {
      return toWebhookResult(payment, false, "FINALIZED_" + payment.getStatus().name());
    }
    if (payment.getStatus() != PaymentStatus.READY
        && payment.getStatus() != PaymentStatus.SUCCESS) {
      return toWebhookResult(payment, false, "UNSUPPORTED_FROM_" + payment.getStatus().name());
    }

    payment.applyProviderMetadata(providerMetadata);
    cancelPaymentWithCompensation(
        payment,
        reason,
        false,
        null,
        "WEBHOOK",
        DEFAULT_WEBHOOK_CANCEL_REASON,
        "WEBHOOK_CANCELLED");
    return toWebhookResult(payment, true, null);
  }

  private boolean isFinalizedStatus(PaymentStatus status) {
    return status == PaymentStatus.FAILED
        || status == PaymentStatus.CANCELLED
        || status == PaymentStatus.TIMEOUT;
  }

  private void compensateCreatedPayments(List<Payment> createdPayments, String reason) {
    for (Payment payment : createdPayments) {
      failReadyPayment(payment, reason);
    }
  }

  private void cancelPaymentWithCompensation(
      Payment payment,
      String reason,
      boolean enforceRefundDeadline,
      Long actorId,
      String actorType,
      String defaultReason,
      String action) {
    cancelPaymentWithCompensation(
        payment, reason, enforceRefundDeadline, actorId, actorType, null, defaultReason, action);
  }

  private void cancelPaymentWithCompensation(
      Payment payment,
      String reason,
      boolean enforceRefundDeadline,
      Long actorId,
      String actorType,
      String actorRole,
      String defaultReason,
      String action) {
    if (payment.getStatus() == PaymentStatus.CANCELLED
        || payment.getStatus() == PaymentStatus.FAILED
        || payment.getStatus() == PaymentStatus.TIMEOUT) {
      return;
    }
    if (payment.getStatus() != PaymentStatus.READY
        && payment.getStatus() != PaymentStatus.SUCCESS) {
      throw new BusinessException(PaymentErrorCode.PAYMENT_INVALID_STATE);
    }

    Reservation reservation = payment.getReservation();
    validateSettlementOpen(reservation);

    if (enforceRefundDeadline && payment.getStatus() == PaymentStatus.SUCCESS) {
      validateRefundDeadline(reservation);
    }

    String normalizedReason = normalizeCancelReason(reason, defaultReason);
    PaymentStatus previousStatus = payment.getStatus();
    payment.markCancelled(normalizedReason);
    operationalMetricsPort.paymentCancelled();
    PaymentReservationTransitionResult transition =
        reservationPaymentPort.cancelForPaymentCancellation(payment);
    boolean resaleOfferIssued = false;
    if (previousStatus == PaymentStatus.SUCCESS) {
      paymentEventPublisher.publishPaymentRefundCompleted(
          payment, normalizedReason, actorType, actorId, MDC.get("traceId"));
    } else {
      resaleOfferIssued = releaseResaleOfferIfPaymentAbandoned(payment);
      transition = reservationPaymentPort.snapshot(payment);
      paymentEventPublisher.publishPaymentFailed(payment, normalizedReason, MDC.get("traceId"));
    }

    seatEventPort.publish(
        new SeatStatusEvent(
            resaleOfferIssued ? SeatEventType.SEAT_HELD : SeatEventType.SEAT_RELEASED,
            null,
            transition.gameId(),
            transition.seatId(),
            transition.seatStatus(),
            transition.reservationStatus(),
            payment.getStatus().name(),
            transition.userId(),
            transition.holdExpiresAt(),
            now()));

    log.info(
        "Payment audit: action={}, actorType={}, actorId={}, paymentRequestId={}, paymentStatus={}, reservationStatus={}, userId={}, gameId={}, seatId={}, reason={}, traceId={}",
        action,
        actorType,
        actorId,
        payment.getPaymentRequestId(),
        payment.getStatus().name(),
        transition.reservationStatus(),
        transition.userId(),
        transition.gameId(),
        transition.seatId(),
        normalizedReason,
        MDC.get("traceId"));
    if ("ADMIN".equals(actorType)) {
      adminAuditLogService.record(
          actorId,
          actorRole == null ? "PAYMENT_ADMIN" : actorRole,
          action,
          "PAYMENT",
          payment.getPaymentRequestId(),
          normalizedReason,
          payment.getBookingChannel().name(),
          "GAME",
          String.valueOf(reservation.getGame().getId()));
    }
  }

  private void validateCancellablePayment(Payment payment) {
    if (payment.getStatus() != PaymentStatus.READY
        && payment.getStatus() != PaymentStatus.SUCCESS) {
      throw new BusinessException(PaymentErrorCode.PAYMENT_INVALID_STATE);
    }
  }

  private void publishSeatStatusEvent(
      Payment payment, PaymentReservationTransitionResult transition, SeatEventType eventType) {
    seatEventPort.publish(
        new SeatStatusEvent(
            eventType,
            null,
            transition.gameId(),
            transition.seatId(),
            transition.seatStatus(),
            transition.reservationStatus(),
            payment.getStatus().name(),
            transition.userId(),
            transition.holdExpiresAt(),
            now()));
  }

  private void recordPaymentAudit(
      Payment payment,
      PaymentReservationTransitionResult transition,
      Long actorId,
      String actorType,
      String actorRole,
      String reason,
      String action) {
    log.info(
        "Payment audit: action={}, actorType={}, actorId={}, paymentRequestId={}, paymentStatus={}, reservationStatus={}, userId={}, gameId={}, seatId={}, reason={}, traceId={}",
        action,
        actorType,
        actorId,
        payment.getPaymentRequestId(),
        payment.getStatus().name(),
        transition.reservationStatus(),
        transition.userId(),
        transition.gameId(),
        transition.seatId(),
        reason,
        MDC.get("traceId"));
    if ("ADMIN".equals(actorType)) {
      adminAuditLogService.record(
          actorId,
          actorRole == null ? "PAYMENT_ADMIN" : actorRole,
          action,
          "PAYMENT",
          payment.getPaymentRequestId(),
          reason,
          payment.getBookingChannel().name(),
          "GAME",
          String.valueOf(transition.gameId()));
    }
  }

  private String normalizeCancelReason(String reason, String fallback) {
    if (reason == null || reason.isBlank()) {
      return fallback;
    }
    return reason.trim();
  }

  private boolean releaseResaleOfferIfPaymentAbandoned(Payment payment) {
    if (payment.getBookingChannel() != BookingChannel.RESALE) {
      return false;
    }
    return resalePort.releaseAcceptedOfferForPaymentAbandonment(payment.getReservation());
  }

  private String validateAndNormalizeAdminReason(String reason) {
    if (reason == null || reason.isBlank()) {
      throw new BusinessException(CommonErrorCode.INVALID_REQUEST);
    }
    return reason.trim();
  }

  private void validateRefundDeadline(Reservation reservation) {
    if (reservation.getStatus() != ReservationStatus.CONFIRMED) {
      return;
    }
    ReservationPolicySnapshot policy =
        reservationPolicyService.resolveForGame(reservation.getGame());
    OffsetDateTime deadline =
        reservation
            .getGame()
            .getStartsAt()
            .minusMinutes(policy.cancellationDeadlineMinutesBeforeGame());
    if (!now().isBefore(deadline)) {
      throw new BusinessException(PaymentErrorCode.PAYMENT_REFUND_DEADLINE_PASSED);
    }
  }

  private void validateSettlementOpen(Reservation reservation) {
    boolean closed =
        gameSettlementRepository
            .findByGameId(reservation.getGame().getId())
            .filter(settlement -> settlement.getStatus() == SettlementStatus.CLOSED)
            .isPresent();
    if (closed) {
      throw new BusinessException(
          CommonErrorCode.INVALID_REQUEST, "정산 마감된 경기는 결제/환불 상태를 변경할 수 없습니다.");
    }
  }

  private void validateBatchEntryRequest(Long userId, PaymentBatchEntryRequestDto request) {
    if (userId == null) {
      throw new BusinessException(CommonErrorCode.UNAUTHORIZED);
    }

    HashSet<Long> seatIds = new HashSet<>();
    HashSet<String> idempotencyKeys = new HashSet<>();
    for (var item : request.items()) {
      if (!seatIds.add(item.seatId()) || !idempotencyKeys.add(item.idempotencyKey())) {
        throw new BusinessException(CommonErrorCode.INVALID_REQUEST);
      }
    }
  }

  private void validateExternalSuccessBatch(Long userId, List<String> paymentRequestIds) {
    for (String paymentRequestId : paymentRequestIds) {
      Payment payment = findPayment(paymentRequestId);
      validateOwner(userId, payment);
      validateSuccessable(payment);
    }
  }

  private void validateExternalFailBatch(Long userId, List<String> paymentRequestIds) {
    for (String paymentRequestId : paymentRequestIds) {
      Payment payment = findPayment(paymentRequestId);
      validateOwner(userId, payment);
      if (payment.getStatus() == PaymentStatus.SUCCESS) {
        throw new BusinessException(PaymentErrorCode.PAYMENT_ALREADY_FINALIZED);
      }
    }
  }

  private void validateExternalCancelBatch(
      Long userId, List<String> paymentRequestIds, boolean enforceRefundDeadline) {
    for (String paymentRequestId : paymentRequestIds) {
      Payment payment = findPayment(paymentRequestId);
      if (userId != null) {
        validateOwner(userId, payment);
      }
      if (payment.getStatus() == PaymentStatus.CANCELLED
          || payment.getStatus() == PaymentStatus.FAILED
          || payment.getStatus() == PaymentStatus.TIMEOUT) {
        continue;
      }
      validateCancellablePayment(payment);
      validateSettlementOpen(payment.getReservation());
      if (enforceRefundDeadline && payment.getStatus() == PaymentStatus.SUCCESS) {
        validateRefundDeadline(payment.getReservation());
      }
    }
  }

  private List<Payment> findPaymentsForUpdate(List<String> paymentRequestIds) {
    List<String> uniqueIds = normalizePaymentRequestIds(paymentRequestIds);
    List<Payment> payments = paymentRepository.findByPaymentRequestIdsForUpdate(uniqueIds);
    if (payments.size() != uniqueIds.size()) {
      throw new BusinessException(PaymentErrorCode.PAYMENT_NOT_FOUND);
    }

    Map<String, Payment> paymentByRequestId =
        payments.stream()
            .collect(Collectors.toMap(Payment::getPaymentRequestId, Function.identity()));

    return uniqueIds.stream().map(paymentByRequestId::get).toList();
  }

  private List<String> normalizePaymentRequestIds(List<String> paymentRequestIds) {
    if (paymentRequestIds == null || paymentRequestIds.isEmpty()) {
      throw new BusinessException(CommonErrorCode.INVALID_REQUEST);
    }
    return new ArrayList<>(new LinkedHashSet<>(paymentRequestIds));
  }

  private Payment findPayment(String paymentRequestId) {
    return paymentRepository
        .findByPaymentRequestId(paymentRequestId)
        .orElseThrow(() -> new BusinessException(PaymentErrorCode.PAYMENT_NOT_FOUND));
  }

  private Payment reloadPayment(String paymentRequestId) {
    entityManager.flush();
    entityManager.clear();
    return findPayment(paymentRequestId);
  }

  private String eventId(String prefix) {
    return prefix + "-" + UUID.randomUUID().toString().replace("-", "");
  }

  private <T> T requireExternalResponse(T response, String detail) {
    if (response == null) {
      throw upstreamUnavailable(detail, new RestClientException("empty response"));
    }
    return response;
  }

  private BusinessException upstreamUnavailable(String detail, RestClientException exception) {
    return new BusinessException(
        CommonErrorCode.UPSTREAM_SERVICE_UNAVAILABLE, detail + ": " + exception.getMessage());
  }

  private void validateOwner(Long userId, Payment payment) {
    if (userId == null) {
      throw new BusinessException(CommonErrorCode.UNAUTHORIZED);
    }
    if (!payment.getReservation().getUserId().equals(userId)) {
      throw new BusinessException(PaymentErrorCode.PAYMENT_NOT_OWNED);
    }
  }

  private PaymentEntryResponseDto toEntryResponse(Payment payment) {
    Reservation reservation = payment.getReservation();
    return new PaymentEntryResponseDto(
        payment.getPaymentRequestId(),
        reservation.getId(),
        reservation.getSeat().getId(),
        payment.getStatus().name(),
        reservation.getStatus().name(),
        reservation.getSeat().getStatus().name(),
        reservation.getHoldExpiresAt());
  }

  private PaymentResultResponseDto toResultResponse(Payment payment) {
    Reservation reservation = payment.getReservation();
    return new PaymentResultResponseDto(
        payment.getPaymentRequestId(),
        payment.getStatus().name(),
        reservation.getStatus().name(),
        reservation.getSeat().getStatus().name(),
        payment.getRespondedAt());
  }

  private WebhookApplyResult toWebhookResult(
      Payment payment, boolean applied, String ignoredReason) {
    Reservation reservation = payment.getReservation();
    return new WebhookApplyResult(
        toResultResponse(payment),
        applied,
        ignoredReason,
        reservation.getUserId(),
        reservation.getGame().getId(),
        reservation.getSeat().getId());
  }

  public record WebhookApplyResult(
      PaymentResultResponseDto paymentResult,
      boolean applied,
      String ignoredReason,
      Long userId,
      Long gameId,
      Long seatId) {}

  private record EntryResult(Payment payment, boolean createdNew) {}

  private OffsetDateTime now() {
    return OffsetDateTime.now(clock);
  }
}

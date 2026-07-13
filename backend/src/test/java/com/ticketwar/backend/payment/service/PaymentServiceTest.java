package com.ticketwar.backend.payment.service;

import static com.ticketwar.backend.support.DomainFixtures.game;
import static com.ticketwar.backend.support.DomainFixtures.payment;
import static com.ticketwar.backend.support.DomainFixtures.reservation;
import static com.ticketwar.backend.support.DomainFixtures.seat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ticketwar.backend.admin.audit.service.AdminAuditLogService;
import com.ticketwar.backend.booking.entity.BookingChannel;
import com.ticketwar.backend.game.entity.Game;
import com.ticketwar.backend.game.entity.Seat;
import com.ticketwar.backend.game.entity.SeatStatus;
import com.ticketwar.backend.global.exception.BusinessException;
import com.ticketwar.backend.global.exception.CommonErrorCode;
import com.ticketwar.backend.integration.config.MsaRuntimeProperties;
import com.ticketwar.backend.integration.payment.PaymentResalePort;
import com.ticketwar.backend.integration.payment.PaymentSeatEventPort;
import com.ticketwar.backend.integration.payment.PaymentTicketPort;
import com.ticketwar.backend.integration.payment.ReservationPaymentAdapter;
import com.ticketwar.backend.integration.payment.ReservationPaymentPort;
import com.ticketwar.backend.integration.paymentservice.ExternalPaymentOperationResponse;
import com.ticketwar.backend.integration.paymentservice.ExternalPaymentServiceClient;
import com.ticketwar.backend.integration.paymentservice.ExternalPaymentSnapshotResponse;
import com.ticketwar.backend.integration.paymentservice.ExternalPaymentSnapshotUpsertRequest;
import com.ticketwar.backend.integration.paymentservice.ExternalPaymentWebhookResponse;
import com.ticketwar.backend.integration.reporting.OperationalMetricsPort;
import com.ticketwar.backend.payment.dto.PaymentBatchEntryItemRequestDto;
import com.ticketwar.backend.payment.dto.PaymentBatchEntryRequestDto;
import com.ticketwar.backend.payment.dto.PaymentBatchResultResponseDto;
import com.ticketwar.backend.payment.dto.PaymentEntryRequestDto;
import com.ticketwar.backend.payment.dto.PaymentEntryResponseDto;
import com.ticketwar.backend.payment.dto.PaymentResultResponseDto;
import com.ticketwar.backend.payment.dto.PaymentWebhookEventType;
import com.ticketwar.backend.payment.entity.Payment;
import com.ticketwar.backend.payment.entity.PaymentMethodType;
import com.ticketwar.backend.payment.entity.PaymentProviderMetadata;
import com.ticketwar.backend.payment.entity.PaymentStatus;
import com.ticketwar.backend.payment.event.service.PaymentDomainEventPublisher;
import com.ticketwar.backend.payment.exception.PaymentErrorCode;
import com.ticketwar.backend.payment.repository.PaymentRepository;
import com.ticketwar.backend.realtime.dto.SeatEventType;
import com.ticketwar.backend.realtime.dto.SeatStatusEvent;
import com.ticketwar.backend.reporting.entity.GameSettlement;
import com.ticketwar.backend.reporting.repository.GameSettlementRepository;
import com.ticketwar.backend.reservation.config.ReservationProperties;
import com.ticketwar.backend.reservation.entity.Reservation;
import com.ticketwar.backend.reservation.entity.ReservationStatus;
import com.ticketwar.backend.reservation.exception.ReservationErrorCode;
import com.ticketwar.backend.reservation.service.ReservationPolicyService;
import com.ticketwar.backend.reservation.service.ReservationPolicySnapshot;
import com.ticketwar.backend.reservation.service.ReservationService;
import jakarta.persistence.EntityManager;
import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class PaymentServiceTest {

  private static final Clock FIXED_CLOCK = Clock.fixed(Instant.now(), ZoneId.systemDefault());

  @Mock private PaymentRepository paymentRepository;
  @Mock private ReservationService reservationService;
  @Mock private ReservationPolicyService reservationPolicyService;
  @Mock private ReservationProperties reservationProperties;
  @Mock private PaymentSeatEventPort seatEventPort;
  @Mock private PaymentTicketPort paymentTicketPort;
  @Mock private AdminAuditLogService adminAuditLogService;
  @Mock private PaymentResalePort resalePort;
  @Mock private GameSettlementRepository gameSettlementRepository;
  @Mock private OperationalMetricsPort operationalMetricsPort;
  @Mock private PaymentDomainEventPublisher paymentEventPublisher;
  @Mock private ExternalPaymentServiceClient externalPaymentServiceClient;
  @Mock private EntityManager entityManager;

  private ReservationPaymentPort reservationPaymentPort;
  private MsaRuntimeProperties msaRuntimeProperties;
  private PaymentService paymentService;

  @BeforeEach
  void setUp() {
    reservationPaymentPort = spy(new ReservationPaymentAdapter());
    msaRuntimeProperties = new MsaRuntimeProperties();
    paymentService =
        new PaymentService(
            paymentRepository,
            reservationService,
            reservationPolicyService,
            reservationProperties,
            seatEventPort,
            reservationPaymentPort,
            paymentTicketPort,
            adminAuditLogService,
            resalePort,
            gameSettlementRepository,
            operationalMetricsPort,
            paymentEventPublisher,
            externalPaymentServiceClient,
            msaRuntimeProperties,
            entityManager,
            FIXED_CLOCK);
    lenient().when(gameSettlementRepository.findByGameId(anyLong())).thenReturn(Optional.empty());
    lenient()
        .when(reservationPolicyService.resolveForGame(any(Game.class)))
        .thenReturn(new ReservationPolicySnapshot(2, 10080, 10, 30));
    lenient()
        .when(externalPaymentServiceClient.syncSnapshot(any()))
        .thenAnswer(
            invocation -> {
              ExternalPaymentSnapshotUpsertRequest request = invocation.getArgument(0);
              return new ExternalPaymentSnapshotResponse(
                  request.paymentRequestId(),
                  request.reservationId(),
                  request.gameId(),
                  request.seatId(),
                  request.userId(),
                  request.amount(),
                  request.status(),
                  request.providerCode(),
                  request.providerTransactionId(),
                  request.paymentMethodType(),
                  request.paymentMethodLabel(),
                  request.receiptNumber(),
                  request.supplyAmount(),
                  request.vatAmount(),
                  request.cashReceiptRequested(),
                  request.taxInvoiceRequested(),
                  request.requestedAt(),
                  request.respondedAt());
            });
  }

  @Test
  void getRefundablePayments_shouldReturnOnlyPaymentsBeforeDeadline() {
    Long userId = 10L;
    Game refundableGame = game(1L);
    ReflectionTestUtils.setField(refundableGame, "startsAt", OffsetDateTime.now().plusHours(2));
    Seat refundableSeat = seat(101L, refundableGame, SeatStatus.BOOKED);
    Reservation refundableReservation =
        reservation(
            2001L,
            userId,
            refundableGame,
            refundableSeat,
            ReservationStatus.CONFIRMED,
            OffsetDateTime.now().plusMinutes(5));
    Payment refundablePayment =
        payment(
            3001L,
            refundableReservation,
            "pay-refundable",
            "idem-refundable",
            120000,
            PaymentStatus.SUCCESS);
    ReflectionTestUtils.setField(
        refundablePayment, "respondedAt", OffsetDateTime.parse("2026-06-10T16:15:00+09:00"));

    Game expiredGame = game(2L);
    ReflectionTestUtils.setField(expiredGame, "startsAt", OffsetDateTime.now().plusMinutes(20));
    Seat expiredSeat = seat(102L, expiredGame, SeatStatus.BOOKED);
    Reservation expiredReservation =
        reservation(
            2002L,
            userId,
            expiredGame,
            expiredSeat,
            ReservationStatus.CONFIRMED,
            OffsetDateTime.now().plusMinutes(5));
    Payment expiredPayment =
        payment(
            3002L,
            expiredReservation,
            "pay-expired",
            "idem-expired",
            130000,
            PaymentStatus.SUCCESS);
    ReflectionTestUtils.setField(
        expiredPayment, "respondedAt", OffsetDateTime.parse("2026-06-10T16:10:00+09:00"));

    when(paymentRepository.findRefundableCandidates(userId, null))
        .thenReturn(List.of(refundablePayment, expiredPayment));
    when(reservationPolicyService.resolveForGame(refundableGame))
        .thenReturn(new ReservationPolicySnapshot(2, 10080, 10, 30));
    when(reservationPolicyService.resolveForGame(expiredGame))
        .thenReturn(new ReservationPolicySnapshot(2, 10080, 10, 30));

    var result = paymentService.getRefundablePayments(userId, null);

    assertEquals(1, result.payments().size());
    assertEquals("pay-refundable", result.payments().get(0).paymentRequestId());
    assertEquals(101L, result.payments().get(0).seatId());
  }

  @Test
  void getRefundablePayments_shouldThrowWhenUserIdMissing() {
    BusinessException exception =
        assertThrows(
            BusinessException.class, () -> paymentService.getRefundablePayments(null, null));

    assertEquals(CommonErrorCode.UNAUTHORIZED, exception.getErrorCode());
  }

  @Test
  void entry_shouldReturnExistingPayment_whenIdempotencyKeyExists() {
    Long userId = 10L;
    Game game = game(1L);
    Seat seat = seat(101L, game, SeatStatus.HELD);
    Reservation reservation =
        reservation(
            500L,
            userId,
            game,
            seat,
            ReservationStatus.PAYMENT_PENDING,
            OffsetDateTime.now().plusMinutes(5));
    Payment existingPayment =
        payment(700L, reservation, "pay_existing", "idem-key", 120000, PaymentStatus.READY);

    when(paymentRepository.findByIdempotencyKey("idem-key"))
        .thenReturn(Optional.of(existingPayment));

    PaymentEntryResponseDto response =
        paymentService.entry(userId, new PaymentEntryRequestDto(1L, 101L, 120000, "idem-key"));

    assertEquals("pay_existing", response.paymentRequestId());
    assertEquals("READY", response.paymentStatus());
    verify(reservationService, never())
        .holdForPayment(any(), any(), any(), any(), any(), any(), any());
    verify(paymentRepository, never()).save(any(Payment.class));
  }

  @Test
  void entry_shouldCreatePayment_whenIdempotencyKeyNotExists() {
    Long userId = 10L;
    Game game = game(1L);
    Seat seat = seat(101L, game, SeatStatus.HELD);
    Reservation reservation =
        reservation(
            501L,
            userId,
            game,
            seat,
            ReservationStatus.PAYMENT_PENDING,
            OffsetDateTime.now().plusMinutes(5));

    when(paymentRepository.findByIdempotencyKey("idem-new")).thenReturn(Optional.empty());
    when(reservationService.holdForPayment(
            eq(userId), eq(1L), eq(101L), eq(100000), isNull(), isNull(), isNull()))
        .thenReturn(reservation);
    when(paymentRepository.save(any(Payment.class)))
        .thenAnswer(
            invocation -> {
              Payment saved = invocation.getArgument(0);
              org.springframework.test.util.ReflectionTestUtils.setField(saved, "id", 900L);
              return saved;
            });

    PaymentEntryResponseDto response =
        paymentService.entry(userId, new PaymentEntryRequestDto(1L, 101L, 100000, "idem-new"));

    assertNotNull(response.paymentRequestId());
    assertEquals("READY", response.paymentStatus());
    assertEquals("PAYMENT_PENDING", response.reservationStatus());
    assertEquals("HELD", response.seatStatus());
    ArgumentCaptor<Payment> paymentCaptor = ArgumentCaptor.forClass(Payment.class);
    verify(paymentRepository).save(paymentCaptor.capture());
    assertEquals(100000, paymentCaptor.getValue().getAmount());
  }

  @Test
  void entry_shouldCreatePaymentServiceSnapshotWhenMsaPaymentIsEnabled() {
    Long userId = 10L;
    Game game = game(1L);
    OffsetDateTime startsAt = OffsetDateTime.now(FIXED_CLOCK).plusDays(1);
    ReflectionTestUtils.setField(game, "startsAt", startsAt);
    Seat seat = seat(101L, game, SeatStatus.HELD);
    Reservation reservation =
        reservation(
            501L,
            userId,
            game,
            seat,
            ReservationStatus.PAYMENT_PENDING,
            OffsetDateTime.now(FIXED_CLOCK).plusMinutes(5));
    msaRuntimeProperties.setPaymentEnabled(true);
    when(reservationPolicyService.resolveForGame(game))
        .thenReturn(new ReservationPolicySnapshot(2, 10080, 30, 45));
    when(paymentRepository.findByIdempotencyKey("idem-msa")).thenReturn(Optional.empty());
    when(reservationService.holdForPayment(
            eq(userId), eq(1L), eq(101L), eq(100000), isNull(), isNull(), isNull()))
        .thenReturn(reservation);
    when(paymentRepository.save(any(Payment.class)))
        .thenAnswer(
            invocation -> {
              Payment saved = invocation.getArgument(0);
              ReflectionTestUtils.setField(saved, "id", 900L);
              return saved;
            });

    paymentService.entry(userId, new PaymentEntryRequestDto(1L, 101L, 100000, "idem-msa"));

    ArgumentCaptor<ExternalPaymentSnapshotUpsertRequest> snapshotCaptor =
        ArgumentCaptor.forClass(ExternalPaymentSnapshotUpsertRequest.class);
    verify(externalPaymentServiceClient).syncSnapshot(snapshotCaptor.capture());
    assertEquals(startsAt.minusMinutes(45), snapshotCaptor.getValue().refundableUntil());
    assertEquals(false, snapshotCaptor.getValue().settlementClosed());
  }

  @Test
  void entry_shouldPropagatePriceChanged_whenRequestedAmountMismatchesSnapshot() {
    Long userId = 10L;
    when(paymentRepository.findByIdempotencyKey("idem-mismatch")).thenReturn(Optional.empty());
    when(reservationService.holdForPayment(
            eq(userId), eq(1L), eq(101L), eq(90000), isNull(), isNull(), isNull()))
        .thenThrow(new BusinessException(ReservationErrorCode.RESERVATION_PRICE_CHANGED));

    BusinessException exception =
        assertThrows(
            BusinessException.class,
            () ->
                paymentService.entry(
                    userId, new PaymentEntryRequestDto(1L, 101L, 90000, "idem-mismatch")));

    assertEquals(ReservationErrorCode.RESERVATION_PRICE_CHANGED, exception.getErrorCode());
    verify(paymentRepository, never()).save(any(Payment.class));
  }

  @Test
  void entryFromResaleOffer_shouldCreatePaymentFromAcceptedOffer() {
    Long userId = 10L;
    Game game = game(1L);
    Seat seat = seat(101L, game, SeatStatus.HELD);
    Reservation reservation =
        reservation(
            502L,
            userId,
            game,
            seat,
            ReservationStatus.PAYMENT_PENDING,
            OffsetDateTime.now().plusMinutes(5));

    when(paymentRepository.findByIdempotencyKey("idem-resale")).thenReturn(Optional.empty());
    when(resalePort.acceptOfferForPayment(any(), any(), any())).thenReturn(reservation);
    when(paymentRepository.save(any(Payment.class)))
        .thenAnswer(
            invocation -> {
              Payment saved = invocation.getArgument(0);
              org.springframework.test.util.ReflectionTestUtils.setField(saved, "id", 901L);
              return saved;
            });

    PaymentEntryResponseDto response =
        paymentService.entryFromResaleOffer(userId, 900L, "idem-resale");

    assertNotNull(response.paymentRequestId());
    assertEquals(502L, response.reservationId());
    assertEquals("READY", response.paymentStatus());
    verify(resalePort).acceptOfferForPayment(any(), any(), any());
    ArgumentCaptor<Payment> paymentCaptor = ArgumentCaptor.forClass(Payment.class);
    verify(paymentRepository).save(paymentCaptor.capture());
    assertEquals(seat.getPrice(), paymentCaptor.getValue().getAmount());
  }

  @Test
  void success_shouldConfirmReservation_whenPaymentIsReady() {
    Long userId = 10L;
    Game game = game(1L);
    Seat seat = seat(101L, game, SeatStatus.HELD);
    Reservation reservation =
        reservation(
            502L,
            userId,
            game,
            seat,
            ReservationStatus.PAYMENT_PENDING,
            OffsetDateTime.now().plusMinutes(5));
    Payment payment =
        payment(701L, reservation, "pay_success", "idem-success", 140000, PaymentStatus.READY);

    when(paymentRepository.findByPaymentRequestIdForUpdate("pay_success"))
        .thenReturn(Optional.of(payment));

    PaymentResultResponseDto response = paymentService.success(userId, "pay_success");

    assertEquals("SUCCESS", response.paymentStatus());
    assertEquals("CONFIRMED", response.reservationStatus());
    assertEquals("BOOKED", response.seatStatus());
    assertEquals(PaymentStatus.SUCCESS, payment.getStatus());
    assertEquals(ReservationStatus.CONFIRMED, reservation.getStatus());
    assertEquals(SeatStatus.BOOKED, seat.getStatus());
    verify(reservationPaymentPort).confirmForPaymentSuccess(payment);
    verify(paymentEventPublisher).publishPaymentSucceeded(eq(payment), any());
    ArgumentCaptor<SeatStatusEvent> eventCaptor = ArgumentCaptor.forClass(SeatStatusEvent.class);
    verify(seatEventPort).publish(eventCaptor.capture());
    assertEquals(SeatEventType.RESERVATION_CONFIRMED, eventCaptor.getValue().eventType());
  }

  @Test
  void success_shouldDelegatePaymentTransitionToExternalServiceWhenMsaPaymentEnabled() {
    msaRuntimeProperties.setPaymentEnabled(true);
    Long userId = 10L;
    Game game = game(1L);
    Seat seat = seat(101L, game, SeatStatus.HELD);
    Reservation reservation =
        reservation(
            502L,
            userId,
            game,
            seat,
            ReservationStatus.PAYMENT_PENDING,
            OffsetDateTime.now(FIXED_CLOCK).plusMinutes(5));
    Payment payment =
        payment(701L, reservation, "pay_success", "idem-success", 140000, PaymentStatus.READY);

    when(paymentRepository.findByPaymentRequestId("pay_success")).thenReturn(Optional.of(payment));
    doAnswer(
            invocation -> {
              payment.markSuccess();
              return new ExternalPaymentOperationResponse(
                  "pay_success",
                  reservation.getId(),
                  PaymentStatus.SUCCESS.name(),
                  true,
                  false,
                  null,
                  OffsetDateTime.now(FIXED_CLOCK));
            })
        .when(externalPaymentServiceClient)
        .succeed(eq("pay_success"), any());

    PaymentResultResponseDto response = paymentService.success(userId, "pay_success");

    assertEquals("SUCCESS", response.paymentStatus());
    assertEquals("CONFIRMED", response.reservationStatus());
    assertEquals("BOOKED", response.seatStatus());
    verify(externalPaymentServiceClient).succeed(eq("pay_success"), any());
    verify(reservationPaymentPort).confirmForPaymentSuccess(payment);
    verify(paymentTicketPort).issueForPaymentSuccess(payment);
    verify(paymentEventPublisher, never()).publishPaymentSucceeded(any(), any());
  }

  @Test
  void success_shouldSkipExternalTransitionAndEnsureTicket_whenMsaPaymentAlreadySucceeded() {
    msaRuntimeProperties.setPaymentEnabled(true);
    Long userId = 10L;
    Game game = game(1L);
    Seat seat = seat(101L, game, SeatStatus.BOOKED);
    Reservation reservation =
        reservation(
            502L,
            userId,
            game,
            seat,
            ReservationStatus.CONFIRMED,
            OffsetDateTime.now(FIXED_CLOCK).plusMinutes(5));
    Payment payment =
        payment(701L, reservation, "pay_success", "idem-success", 140000, PaymentStatus.SUCCESS);

    when(paymentRepository.findByPaymentRequestId("pay_success")).thenReturn(Optional.of(payment));

    PaymentResultResponseDto response = paymentService.success(userId, "pay_success");

    assertEquals("SUCCESS", response.paymentStatus());
    assertEquals("CONFIRMED", response.reservationStatus());
    verify(externalPaymentServiceClient, never()).succeed(anyString(), any());
    verify(reservationPaymentPort, never()).confirmForPaymentSuccess(any());
    verify(paymentTicketPort).issueForPaymentSuccess(payment);
    verify(seatEventPort, never()).publish(any());
  }

  @Test
  void success_shouldRepairReservationAndTicket_whenMsaPaymentSucceededBeforeDownstream() {
    msaRuntimeProperties.setPaymentEnabled(true);
    Long userId = 10L;
    Game game = game(1L);
    Seat seat = seat(101L, game, SeatStatus.HELD);
    Reservation reservation =
        reservation(
            502L,
            userId,
            game,
            seat,
            ReservationStatus.PAYMENT_PENDING,
            OffsetDateTime.now(FIXED_CLOCK).plusMinutes(5));
    Payment payment =
        payment(701L, reservation, "pay_success", "idem-success", 140000, PaymentStatus.SUCCESS);

    when(paymentRepository.findByPaymentRequestId("pay_success")).thenReturn(Optional.of(payment));

    PaymentResultResponseDto response = paymentService.success(userId, "pay_success");

    assertEquals("SUCCESS", response.paymentStatus());
    assertEquals("CONFIRMED", response.reservationStatus());
    assertEquals("BOOKED", response.seatStatus());
    verify(externalPaymentServiceClient, never()).succeed(anyString(), any());
    verify(reservationPaymentPort).confirmForPaymentSuccess(payment);
    verify(paymentTicketPort).issueForPaymentSuccess(payment);
    verify(seatEventPort).publish(any(SeatStatusEvent.class));
  }

  @Test
  void success_shouldThrowWhenHoldExpired_andMarkCancelled() {
    Long userId = 10L;
    Game game = game(1L);
    Seat seat = seat(101L, game, SeatStatus.HELD);
    Reservation reservation =
        reservation(
            503L,
            userId,
            game,
            seat,
            ReservationStatus.PAYMENT_PENDING,
            OffsetDateTime.now().minusMinutes(1));
    Payment payment =
        payment(702L, reservation, "pay_expired", "idem-expired", 140000, PaymentStatus.READY);

    when(paymentRepository.findByPaymentRequestIdForUpdate("pay_expired"))
        .thenReturn(Optional.of(payment));

    BusinessException exception =
        assertThrows(BusinessException.class, () -> paymentService.success(userId, "pay_expired"));
    assertEquals(PaymentErrorCode.PAYMENT_HOLD_EXPIRED, exception.getErrorCode());
    assertEquals(PaymentStatus.CANCELLED, payment.getStatus());
    assertEquals(ReservationStatus.EXPIRED, reservation.getStatus());
    assertEquals(SeatStatus.AVAILABLE, seat.getStatus());
    verify(reservationPaymentPort).expireForPaymentHoldExpired(payment);
    verify(seatEventPort).publish(any(SeatStatusEvent.class));
  }

  @Test
  void fail_shouldMarkFailed_andReleaseSeat() {
    Long userId = 10L;
    Game game = game(1L);
    Seat seat = seat(101L, game, SeatStatus.HELD);
    Reservation reservation =
        reservation(
            504L,
            userId,
            game,
            seat,
            ReservationStatus.PAYMENT_PENDING,
            OffsetDateTime.now().plusMinutes(5));
    Payment payment =
        payment(703L, reservation, "pay_fail", "idem-fail", 140000, PaymentStatus.READY);

    when(paymentRepository.findByPaymentRequestIdForUpdate("pay_fail"))
        .thenReturn(Optional.of(payment));

    PaymentResultResponseDto response = paymentService.fail(userId, "pay_fail", "pg timeout");

    assertEquals("FAILED", response.paymentStatus());
    assertEquals("FAILED", response.reservationStatus());
    assertEquals("AVAILABLE", response.seatStatus());
    assertEquals("pg timeout", payment.getFailReason());
    assertEquals(SeatStatus.AVAILABLE, seat.getStatus());
    verify(reservationPaymentPort).failForPaymentFailure(payment);
    ArgumentCaptor<SeatStatusEvent> eventCaptor = ArgumentCaptor.forClass(SeatStatusEvent.class);
    verify(seatEventPort).publish(eventCaptor.capture());
    assertEquals(SeatEventType.PAYMENT_FAILED, eventCaptor.getValue().eventType());
  }

  @Test
  void fail_shouldReleaseAcceptedResaleOffer_whenResalePaymentFails() {
    Long userId = 10L;
    Game game = game(1L);
    Seat seat = seat(101L, game, SeatStatus.HELD);
    Reservation reservation =
        new Reservation(
            userId,
            game,
            seat,
            ReservationStatus.PAYMENT_PENDING,
            OffsetDateTime.now().plusMinutes(5),
            BookingChannel.RESALE,
            seat.getPrice());
    ReflectionTestUtils.setField(reservation, "id", 506L);
    Payment payment =
        payment(
            705L, reservation, "pay_resale_fail", "idem-resale-fail", 100000, PaymentStatus.READY);

    when(paymentRepository.findByPaymentRequestIdForUpdate("pay_resale_fail"))
        .thenReturn(Optional.of(payment));
    when(resalePort.releaseAcceptedOfferForPaymentAbandonment(reservation))
        .thenAnswer(
            invocation -> {
              seat.markAdminHeld();
              return true;
            });

    PaymentResultResponseDto response = paymentService.fail(userId, "pay_resale_fail", "pg fail");

    assertEquals("FAILED", response.paymentStatus());
    assertEquals("ADMIN_HELD", response.seatStatus());
    verify(resalePort).releaseAcceptedOfferForPaymentAbandonment(reservation);
    ArgumentCaptor<SeatStatusEvent> eventCaptor = ArgumentCaptor.forClass(SeatStatusEvent.class);
    verify(seatEventPort).publish(eventCaptor.capture());
    assertEquals(SeatEventType.SEAT_HELD, eventCaptor.getValue().eventType());
  }

  @Test
  void fail_shouldReturnExistingResult_whenPaymentAlreadyFailed() {
    Long userId = 10L;
    Game game = game(1L);
    Seat seat = seat(101L, game, SeatStatus.AVAILABLE);
    Reservation reservation =
        reservation(
            505L,
            userId,
            game,
            seat,
            ReservationStatus.FAILED,
            OffsetDateTime.now().plusMinutes(5));
    Payment payment =
        payment(
            704L, reservation, "pay_already_failed", "idem-failed", 140000, PaymentStatus.FAILED);

    when(paymentRepository.findByPaymentRequestIdForUpdate(anyString()))
        .thenReturn(Optional.of(payment));

    PaymentResultResponseDto response =
        paymentService.fail(userId, "pay_already_failed", "ignored");

    assertEquals("FAILED", response.paymentStatus());
    verify(seatEventPort, never()).publish(any(SeatStatusEvent.class));
  }

  @Test
  void cancel_shouldCancelReadyPayment_andReleaseSeat() {
    Long userId = 10L;
    Game game = game(1L);
    Seat seat = seat(201L, game, SeatStatus.HELD);
    Reservation reservation =
        reservation(
            901L,
            userId,
            game,
            seat,
            ReservationStatus.PAYMENT_PENDING,
            OffsetDateTime.now().plusMinutes(5));
    Payment payment =
        payment(
            1201L,
            reservation,
            "pay-cancel-ready",
            "idem-cancel-ready",
            150000,
            PaymentStatus.READY);

    when(paymentRepository.findByPaymentRequestIdForUpdate("pay-cancel-ready"))
        .thenReturn(Optional.of(payment));

    PaymentResultResponseDto response = paymentService.cancel(userId, "pay-cancel-ready", null);

    assertEquals("CANCELLED", response.paymentStatus());
    assertEquals("CANCELLED", response.reservationStatus());
    assertEquals("AVAILABLE", response.seatStatus());
    assertEquals(PaymentStatus.CANCELLED, payment.getStatus());
    assertEquals(ReservationStatus.CANCELLED, reservation.getStatus());
    assertEquals(SeatStatus.AVAILABLE, seat.getStatus());
    assertEquals("Payment cancelled by user", payment.getFailReason());
    verify(reservationPaymentPort).cancelForPaymentCancellation(payment);
    ArgumentCaptor<SeatStatusEvent> eventCaptor = ArgumentCaptor.forClass(SeatStatusEvent.class);
    verify(seatEventPort).publish(eventCaptor.capture());
    assertEquals(SeatEventType.SEAT_RELEASED, eventCaptor.getValue().eventType());
    verify(paymentEventPublisher)
        .publishPaymentFailed(eq(payment), eq("Payment cancelled by user"), any());
    verify(resalePort, never()).issueOfferForReleasedSeat(any(Seat.class));
  }

  @Test
  void cancel_shouldThrowWhenRefundDeadlinePassed_whenPaymentAlreadySuccess() {
    Long userId = 10L;
    Game game = game(1L);
    ReflectionTestUtils.setField(game, "startsAt", OffsetDateTime.now().plusMinutes(20));
    Seat seat = seat(202L, game, SeatStatus.BOOKED);
    Reservation reservation =
        reservation(
            902L,
            userId,
            game,
            seat,
            ReservationStatus.CONFIRMED,
            OffsetDateTime.now().plusMinutes(5));
    Payment payment =
        payment(
            1202L,
            reservation,
            "pay-cancel-deadline",
            "idem-cancel-deadline",
            150000,
            PaymentStatus.SUCCESS);
    when(paymentRepository.findByPaymentRequestIdForUpdate("pay-cancel-deadline"))
        .thenReturn(Optional.of(payment));
    when(reservationPolicyService.resolveForGame(game))
        .thenReturn(new ReservationPolicySnapshot(2, 10080, 10, 30));

    BusinessException exception =
        assertThrows(
            BusinessException.class,
            () -> paymentService.cancel(userId, "pay-cancel-deadline", "사용자 환불"));

    assertEquals(PaymentErrorCode.PAYMENT_REFUND_DEADLINE_PASSED, exception.getErrorCode());
    assertEquals(PaymentStatus.SUCCESS, payment.getStatus());
    assertEquals(ReservationStatus.CONFIRMED, reservation.getStatus());
    assertEquals(SeatStatus.BOOKED, seat.getStatus());
    verify(seatEventPort, never()).publish(any(SeatStatusEvent.class));
  }

  @Test
  void cancelByAdmin_shouldCancelSuccessPayment_whenRefundDeadlinePassed() {
    Long adminId = 99L;
    Game game = game(1L);
    ReflectionTestUtils.setField(game, "startsAt", OffsetDateTime.now().plusMinutes(20));
    Seat seat = seat(203L, game, SeatStatus.BOOKED);
    Reservation reservation =
        reservation(
            903L,
            10L,
            game,
            seat,
            ReservationStatus.CONFIRMED,
            OffsetDateTime.now().plusMinutes(5));
    Payment payment =
        payment(
            1203L,
            reservation,
            "pay-admin-cancel",
            "idem-admin-cancel",
            150000,
            PaymentStatus.SUCCESS);

    when(paymentRepository.findByPaymentRequestIdForUpdate("pay-admin-cancel"))
        .thenReturn(Optional.of(payment));

    PaymentResultResponseDto response =
        paymentService.cancelByAdmin(adminId, "pay-admin-cancel", "웹훅 장애 수동 보상");

    assertEquals("CANCELLED", response.paymentStatus());
    assertEquals("CANCELLED", response.reservationStatus());
    assertEquals("AVAILABLE", response.seatStatus());
    assertEquals("웹훅 장애 수동 보상", payment.getFailReason());
    verify(reservationPaymentPort).cancelForPaymentCancellation(payment);
    verify(reservationPolicyService, never()).resolveForGame(game);
    verify(paymentEventPublisher)
        .publishPaymentRefundCompleted(
            eq(payment), eq("웹훅 장애 수동 보상"), eq("ADMIN"), eq(adminId), any());
    verify(adminAuditLogService)
        .record(
            adminId,
            "PAYMENT_ADMIN",
            "ADMIN_REFUND_COMPENSATION",
            "PAYMENT",
            "pay-admin-cancel",
            "웹훅 장애 수동 보상",
            "ONLINE",
            "GAME",
            String.valueOf(game.getId()));
  }

  @Test
  void cancelByAdmin_shouldThrowInvalidRequest_whenReasonBlank() {
    BusinessException exception =
        assertThrows(
            BusinessException.class,
            () -> paymentService.cancelByAdmin(1L, "pay-admin-cancel", "   "));

    assertEquals(CommonErrorCode.INVALID_REQUEST, exception.getErrorCode());
  }

  @Test
  void cancelByAdmin_shouldThrowWhenGameSettlementClosed() {
    Long adminId = 99L;
    Game game = game(1L);
    Seat seat = seat(204L, game, SeatStatus.BOOKED);
    Reservation reservation =
        reservation(
            904L,
            10L,
            game,
            seat,
            ReservationStatus.CONFIRMED,
            OffsetDateTime.now().plusMinutes(5));
    Payment payment =
        payment(
            1204L,
            reservation,
            "pay-admin-settlement-closed",
            "idem-admin-settlement-closed",
            150000,
            PaymentStatus.SUCCESS);
    GameSettlement settlement = GameSettlement.open(game, OffsetDateTime.now());
    settlement.close(adminId, "정산 마감", OffsetDateTime.now());

    when(paymentRepository.findByPaymentRequestIdForUpdate("pay-admin-settlement-closed"))
        .thenReturn(Optional.of(payment));
    when(gameSettlementRepository.findByGameId(game.getId())).thenReturn(Optional.of(settlement));

    BusinessException exception =
        assertThrows(
            BusinessException.class,
            () ->
                paymentService.cancelByAdmin(adminId, "pay-admin-settlement-closed", "마감 후 취소 시도"));

    assertEquals(CommonErrorCode.INVALID_REQUEST, exception.getErrorCode());
    assertEquals(PaymentStatus.SUCCESS, payment.getStatus());
    assertEquals(ReservationStatus.CONFIRMED, reservation.getStatus());
    assertEquals(SeatStatus.BOOKED, seat.getStatus());
    verify(reservationPaymentPort, never()).cancelForPaymentCancellation(payment);
    verify(paymentEventPublisher, never())
        .publishPaymentRefundCompleted(
            any(Payment.class), anyString(), anyString(), anyLong(), anyString());
    verify(seatEventPort, never()).publish(any(SeatStatusEvent.class));
  }

  @Test
  void entryBatch_shouldCompensateCreatedPayments_whenSecondSeatFails() {
    Long userId = 10L;
    Game game = game(1L);
    Seat firstSeat = seat(101L, game, SeatStatus.HELD);
    Reservation firstReservation =
        reservation(
            601L,
            userId,
            game,
            firstSeat,
            ReservationStatus.PAYMENT_PENDING,
            OffsetDateTime.now().plusMinutes(5));

    when(paymentRepository.findByIdempotencyKey("idem-101")).thenReturn(Optional.empty());
    when(paymentRepository.findByIdempotencyKey("idem-102")).thenReturn(Optional.empty());
    when(reservationService.holdForPayment(
            eq(userId), eq(1L), eq(101L), eq(100000), isNull(), isNull(), isNull()))
        .thenReturn(firstReservation);
    when(reservationService.holdForPayment(
            eq(userId), eq(1L), eq(102L), eq(100000), isNull(), isNull(), isNull()))
        .thenThrow(new BusinessException(ReservationErrorCode.SEAT_ALREADY_HELD));
    final Payment[] createdPayment = new Payment[1];
    when(paymentRepository.save(any(Payment.class)))
        .thenAnswer(
            invocation -> {
              Payment saved = invocation.getArgument(0);
              createdPayment[0] = saved;
              org.springframework.test.util.ReflectionTestUtils.setField(saved, "id", 999L);
              return saved;
            });

    PaymentBatchEntryRequestDto request =
        new PaymentBatchEntryRequestDto(
            1L,
            List.of(
                new PaymentBatchEntryItemRequestDto(101L, 100000, "idem-101"),
                new PaymentBatchEntryItemRequestDto(102L, 100000, "idem-102")));

    BusinessException exception =
        assertThrows(BusinessException.class, () -> paymentService.entryBatch(userId, request));

    assertEquals(ReservationErrorCode.SEAT_ALREADY_HELD, exception.getErrorCode());
    assertEquals(PaymentStatus.FAILED, createdPayment[0].getStatus());
    assertEquals(ReservationStatus.FAILED, firstReservation.getStatus());
    assertEquals(SeatStatus.AVAILABLE, firstSeat.getStatus());
    verify(seatEventPort).publish(any(SeatStatusEvent.class));
  }

  @Test
  void successBatch_shouldConfirmAllReadyPayments() {
    Long userId = 10L;
    Game game = game(1L);
    Seat seat101 = seat(101L, game, SeatStatus.HELD);
    Seat seat102 = seat(102L, game, SeatStatus.HELD);
    Reservation reservation101 =
        reservation(
            701L,
            userId,
            game,
            seat101,
            ReservationStatus.PAYMENT_PENDING,
            OffsetDateTime.now().plusMinutes(5));
    Reservation reservation102 =
        reservation(
            702L,
            userId,
            game,
            seat102,
            ReservationStatus.PAYMENT_PENDING,
            OffsetDateTime.now().plusMinutes(5));
    Payment payment101 =
        payment(801L, reservation101, "pay-101", "idem-101", 120000, PaymentStatus.READY);
    Payment payment102 =
        payment(802L, reservation102, "pay-102", "idem-102", 120000, PaymentStatus.READY);

    when(paymentRepository.findByPaymentRequestIdsForUpdate(List.of("pay-101", "pay-102")))
        .thenReturn(List.of(payment101, payment102));

    PaymentBatchResultResponseDto response =
        paymentService.successBatch(userId, List.of("pay-101", "pay-102"));

    assertEquals(2, response.payments().size());
    assertEquals("SUCCESS", response.payments().get(0).paymentStatus());
    assertEquals("SUCCESS", response.payments().get(1).paymentStatus());
    assertEquals(ReservationStatus.CONFIRMED, reservation101.getStatus());
    assertEquals(ReservationStatus.CONFIRMED, reservation102.getStatus());
    assertEquals(SeatStatus.BOOKED, seat101.getStatus());
    assertEquals(SeatStatus.BOOKED, seat102.getStatus());
  }

  @Test
  void failBatch_shouldFailAllReadyPayments() {
    Long userId = 10L;
    Game game = game(1L);
    Seat seat101 = seat(101L, game, SeatStatus.HELD);
    Seat seat102 = seat(102L, game, SeatStatus.HELD);
    Reservation reservation101 =
        reservation(
            801L,
            userId,
            game,
            seat101,
            ReservationStatus.PAYMENT_PENDING,
            OffsetDateTime.now().plusMinutes(5));
    Reservation reservation102 =
        reservation(
            802L,
            userId,
            game,
            seat102,
            ReservationStatus.PAYMENT_PENDING,
            OffsetDateTime.now().plusMinutes(5));
    Payment payment101 =
        payment(901L, reservation101, "pay-fail-101", "idem-f-101", 120000, PaymentStatus.READY);
    Payment payment102 =
        payment(902L, reservation102, "pay-fail-102", "idem-f-102", 120000, PaymentStatus.READY);

    when(paymentRepository.findByPaymentRequestIdsForUpdate(
            List.of("pay-fail-101", "pay-fail-102")))
        .thenReturn(List.of(payment101, payment102));

    PaymentBatchResultResponseDto response =
        paymentService.failBatch(userId, List.of("pay-fail-101", "pay-fail-102"), "user cancel");

    assertEquals(2, response.payments().size());
    assertEquals("FAILED", response.payments().get(0).paymentStatus());
    assertEquals("FAILED", response.payments().get(1).paymentStatus());
    assertEquals(ReservationStatus.FAILED, reservation101.getStatus());
    assertEquals(ReservationStatus.FAILED, reservation102.getStatus());
    assertEquals(SeatStatus.AVAILABLE, seat101.getStatus());
    assertEquals(SeatStatus.AVAILABLE, seat102.getStatus());
  }

  @Test
  void applyWebhookEvent_shouldConfirmPayment_whenReadyAndSucceededEvent() {
    Long userId = 10L;
    Game game = game(1L);
    Seat seat = seat(101L, game, SeatStatus.HELD);
    Reservation reservation =
        reservation(
            901L,
            userId,
            game,
            seat,
            ReservationStatus.PAYMENT_PENDING,
            OffsetDateTime.now().plusMinutes(5));
    Payment payment =
        payment(
            1001L, reservation, "pay-webhook-success", "idem-wh-1", 120000, PaymentStatus.READY);

    when(paymentRepository.findByPaymentRequestIdForUpdate("pay-webhook-success"))
        .thenReturn(Optional.of(payment));

    PaymentService.WebhookApplyResult result =
        paymentService.applyWebhookEvent(
            "pay-webhook-success",
            PaymentWebhookEventType.PAYMENT_SUCCEEDED,
            null,
            new PaymentProviderMetadata(
                "TICKET_WAR_LIVE",
                "tx_live_1",
                PaymentMethodType.CARD,
                "신용카드",
                "rcpt_live_1",
                109091,
                10909,
                false,
                false));

    assertEquals(true, result.applied());
    assertEquals("SUCCESS", result.paymentResult().paymentStatus());
    assertEquals(PaymentStatus.SUCCESS, payment.getStatus());
    assertEquals("TICKET_WAR_LIVE", payment.getProviderCode());
    assertEquals("tx_live_1", payment.getProviderTransactionId());
    assertEquals(PaymentMethodType.CARD, payment.getPaymentMethodType());
    assertEquals("rcpt_live_1", payment.getReceiptNumber());
    assertEquals(109091, payment.getSupplyAmount());
    assertEquals(10909, payment.getVatAmount());
    assertEquals(ReservationStatus.CONFIRMED, reservation.getStatus());
    assertEquals(SeatStatus.BOOKED, seat.getStatus());
    verify(reservationPaymentPort).confirmForPaymentSuccess(payment);
    verify(paymentEventPublisher).publishPaymentSucceeded(eq(payment), any());
  }

  @Test
  void getReceipt_shouldReturnOperationalProof_whenOwnerMatches() {
    Long userId = 10L;
    Game game = game(1L);
    Seat seat = seat(101L, game, SeatStatus.BOOKED);
    Reservation reservation =
        reservation(901L, userId, game, seat, ReservationStatus.CONFIRMED, null);
    Payment payment =
        payment(1001L, reservation, "pay-receipt", "idem-receipt", 120000, PaymentStatus.SUCCESS);
    payment.applyProviderMetadata(
        new PaymentProviderMetadata(
            "TICKET_WAR_LIVE",
            "tx_receipt",
            PaymentMethodType.EASY_PAY,
            "간편결제",
            "rcpt_receipt",
            109091,
            10909,
            false,
            false));
    when(paymentRepository.findByPaymentRequestId("pay-receipt")).thenReturn(Optional.of(payment));

    var response = paymentService.getReceipt(userId, "pay-receipt");

    assertEquals("pay-receipt", response.paymentRequestId());
    assertEquals("rcpt_receipt", response.receiptNumber());
    assertEquals("TICKET_WAR_LIVE", response.providerCode());
    assertEquals("EASY_PAY", response.paymentMethodType());
    assertEquals("간편결제", response.paymentMethodLabel());
    assertEquals(120000, response.amount());
  }

  @Test
  void applyWebhookEvent_shouldIgnoreWhenAlreadySuccess() {
    Long userId = 10L;
    Game game = game(1L);
    Seat seat = seat(101L, game, SeatStatus.BOOKED);
    Reservation reservation =
        reservation(
            902L,
            userId,
            game,
            seat,
            ReservationStatus.CONFIRMED,
            OffsetDateTime.now().plusMinutes(5));
    Payment payment =
        payment(
            1002L,
            reservation,
            "pay-webhook-dup-success",
            "idem-wh-2",
            120000,
            PaymentStatus.SUCCESS);
    ReflectionTestUtils.setField(payment, "respondedAt", OffsetDateTime.now());

    when(paymentRepository.findByPaymentRequestIdForUpdate("pay-webhook-dup-success"))
        .thenReturn(Optional.of(payment));

    PaymentService.WebhookApplyResult result =
        paymentService.applyWebhookEvent(
            "pay-webhook-dup-success", PaymentWebhookEventType.PAYMENT_SUCCEEDED, null);

    assertEquals(false, result.applied());
    assertEquals("ALREADY_SUCCESS", result.ignoredReason());
    assertEquals("SUCCESS", result.paymentResult().paymentStatus());
  }

  @Test
  void applyWebhookEvent_shouldBridgeTicketIssue_whenMsaPaymentWebhookSucceeded() {
    msaRuntimeProperties.setPaymentEnabled(true);
    Long userId = 10L;
    Game game = game(1L);
    Seat seat = seat(101L, game, SeatStatus.HELD);
    Reservation reservation =
        reservation(
            902L,
            userId,
            game,
            seat,
            ReservationStatus.PAYMENT_PENDING,
            OffsetDateTime.now(FIXED_CLOCK).plusMinutes(5));
    Payment payment =
        payment(
            1002L,
            reservation,
            "pay-webhook-msa-success",
            "idem-wh-msa",
            120000,
            PaymentStatus.READY);

    when(paymentRepository.findByPaymentRequestId("pay-webhook-msa-success"))
        .thenReturn(Optional.of(payment));
    doAnswer(
            invocation -> {
              payment.markSuccess();
              return new ExternalPaymentWebhookResponse(
                  "evt-1",
                  "pay-webhook-msa-success",
                  PaymentWebhookEventType.PAYMENT_SUCCEEDED.name(),
                  true,
                  false,
                  null,
                  PaymentStatus.SUCCESS.name(),
                  OffsetDateTime.now(FIXED_CLOCK));
            })
        .when(externalPaymentServiceClient)
        .handleWebhook(any());

    PaymentService.WebhookApplyResult result =
        paymentService.applyWebhookEvent(
            "pay-webhook-msa-success", PaymentWebhookEventType.PAYMENT_SUCCEEDED, null);

    assertEquals(true, result.applied());
    assertEquals("SUCCESS", result.paymentResult().paymentStatus());
    verify(reservationPaymentPort).confirmForPaymentSuccess(payment);
    verify(paymentTicketPort).issueForPaymentSuccess(payment);
    verify(seatEventPort).publish(any(SeatStatusEvent.class));
  }

  @Test
  void applyWebhookEvent_shouldKeepExternalIgnoredReason_whenMsaPaymentWebhookDuplicated() {
    msaRuntimeProperties.setPaymentEnabled(true);
    Long userId = 10L;
    Game game = game(1L);
    Seat seat = seat(101L, game, SeatStatus.BOOKED);
    Reservation reservation =
        reservation(
            902L,
            userId,
            game,
            seat,
            ReservationStatus.CONFIRMED,
            OffsetDateTime.now(FIXED_CLOCK).plusMinutes(5));
    Payment payment =
        payment(
            1002L,
            reservation,
            "pay-webhook-msa-duplicate",
            "idem-wh-dup",
            120000,
            PaymentStatus.SUCCESS);

    when(paymentRepository.findByPaymentRequestId("pay-webhook-msa-duplicate"))
        .thenReturn(Optional.of(payment));
    when(externalPaymentServiceClient.handleWebhook(any()))
        .thenReturn(
            new ExternalPaymentWebhookResponse(
                "evt-duplicate",
                "pay-webhook-msa-duplicate",
                PaymentWebhookEventType.PAYMENT_SUCCEEDED.name(),
                false,
                true,
                "ALREADY_SUCCESS",
                PaymentStatus.SUCCESS.name(),
                OffsetDateTime.now(FIXED_CLOCK)));

    PaymentService.WebhookApplyResult result =
        paymentService.applyWebhookEvent(
            "pay-webhook-msa-duplicate", PaymentWebhookEventType.PAYMENT_SUCCEEDED, null);

    assertEquals(false, result.applied());
    assertEquals("ALREADY_SUCCESS", result.ignoredReason());
    assertEquals("SUCCESS", result.paymentResult().paymentStatus());
    verify(reservationPaymentPort, never()).confirmForPaymentSuccess(any());
    verify(paymentTicketPort).issueForPaymentSuccess(payment);
  }

  @Test
  void applyWebhookEvent_shouldIgnoreLateSuccess_whenPaymentAlreadyFailed() {
    Long userId = 10L;
    Game game = game(1L);
    Seat seat = seat(101L, game, SeatStatus.AVAILABLE);
    Reservation reservation =
        reservation(
            903L,
            userId,
            game,
            seat,
            ReservationStatus.FAILED,
            OffsetDateTime.now().plusMinutes(5));
    Payment payment =
        payment(
            1003L,
            reservation,
            "pay-webhook-late-success",
            "idem-wh-3",
            120000,
            PaymentStatus.FAILED);
    ReflectionTestUtils.setField(payment, "respondedAt", OffsetDateTime.now());

    when(paymentRepository.findByPaymentRequestIdForUpdate("pay-webhook-late-success"))
        .thenReturn(Optional.of(payment));

    PaymentService.WebhookApplyResult result =
        paymentService.applyWebhookEvent(
            "pay-webhook-late-success", PaymentWebhookEventType.PAYMENT_SUCCEEDED, null);

    assertEquals(false, result.applied());
    assertEquals("FINALIZED_FAILED", result.ignoredReason());
    assertEquals("FAILED", result.paymentResult().paymentStatus());
  }

  @Test
  void applyWebhookEvent_shouldFailAndReleaseSeat_whenReadyAndFailedEvent() {
    Long userId = 10L;
    Game game = game(1L);
    Seat seat = seat(101L, game, SeatStatus.HELD);
    Reservation reservation =
        reservation(
            904L,
            userId,
            game,
            seat,
            ReservationStatus.PAYMENT_PENDING,
            OffsetDateTime.now().plusMinutes(5));
    Payment payment =
        payment(1004L, reservation, "pay-webhook-failed", "idem-wh-4", 120000, PaymentStatus.READY);

    when(paymentRepository.findByPaymentRequestIdForUpdate("pay-webhook-failed"))
        .thenReturn(Optional.of(payment));

    PaymentService.WebhookApplyResult result =
        paymentService.applyWebhookEvent(
            "pay-webhook-failed", PaymentWebhookEventType.PAYMENT_FAILED, "pg timeout");

    assertEquals(true, result.applied());
    assertEquals("FAILED", result.paymentResult().paymentStatus());
    assertEquals(ReservationStatus.FAILED, reservation.getStatus());
    assertEquals(SeatStatus.AVAILABLE, seat.getStatus());
    assertEquals("pg timeout", payment.getFailReason());
  }

  @Test
  void applyWebhookEvent_shouldCancelAndReleaseSeat_whenCancelledEvent() {
    Long userId = 10L;
    Game game = game(1L);
    Seat seat = seat(204L, game, SeatStatus.HELD);
    Reservation reservation =
        reservation(
            904L,
            userId,
            game,
            seat,
            ReservationStatus.PAYMENT_PENDING,
            OffsetDateTime.now().plusMinutes(5));
    Payment payment =
        payment(
            1204L,
            reservation,
            "pay-webhook-cancelled",
            "idem-wh-cancelled",
            120000,
            PaymentStatus.READY);

    when(paymentRepository.findByPaymentRequestIdForUpdate("pay-webhook-cancelled"))
        .thenReturn(Optional.of(payment));

    PaymentService.WebhookApplyResult result =
        paymentService.applyWebhookEvent(
            "pay-webhook-cancelled", PaymentWebhookEventType.PAYMENT_CANCELLED, null);

    assertEquals(true, result.applied());
    assertEquals("CANCELLED", result.paymentResult().paymentStatus());
    assertEquals(ReservationStatus.CANCELLED, reservation.getStatus());
    assertEquals(SeatStatus.AVAILABLE, seat.getStatus());
    assertEquals("Webhook payment cancelled", payment.getFailReason());
    ArgumentCaptor<SeatStatusEvent> eventCaptor = ArgumentCaptor.forClass(SeatStatusEvent.class);
    verify(seatEventPort).publish(eventCaptor.capture());
    assertEquals(SeatEventType.SEAT_RELEASED, eventCaptor.getValue().eventType());
  }
}

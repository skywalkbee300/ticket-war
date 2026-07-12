package com.ticketwar.backend.payment.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.ticketwar.backend.global.exception.BusinessException;
import com.ticketwar.backend.global.exception.CommonErrorCode;
import com.ticketwar.backend.payment.config.PaymentCheckoutProperties;
import com.ticketwar.backend.payment.dto.PaymentCheckoutCompleteRequestDto;
import com.ticketwar.backend.payment.dto.PaymentCheckoutCompleteResponseDto;
import com.ticketwar.backend.payment.dto.PaymentCheckoutOutcome;
import com.ticketwar.backend.payment.dto.PaymentCheckoutPrepareRequestDto;
import com.ticketwar.backend.payment.dto.PaymentCheckoutPrepareResponseDto;
import com.ticketwar.backend.payment.dto.PaymentResultResponseDto;
import com.ticketwar.backend.payment.dto.PaymentWebhookEventType;
import com.ticketwar.backend.payment.entity.Payment;
import com.ticketwar.backend.payment.entity.PaymentProviderMetadata;
import com.ticketwar.backend.payment.entity.PaymentStatus;
import com.ticketwar.backend.payment.exception.PaymentErrorCode;
import com.ticketwar.backend.payment.provider.PaymentProviderAdapter;
import com.ticketwar.backend.payment.provider.PaymentProviderResolver;
import com.ticketwar.backend.payment.repository.PaymentRepository;
import com.ticketwar.backend.reservation.entity.ReservationStatus;
import com.ticketwar.backend.support.DomainFixtures;
import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class PaymentCheckoutServiceTest {

  private static final Clock FIXED_CLOCK =
      Clock.fixed(Instant.parse("2026-07-01T00:00:00Z"), ZoneOffset.UTC);
  private static final OffsetDateTime NOW = OffsetDateTime.now(FIXED_CLOCK);

  @Mock private PaymentRepository paymentRepository;
  @Mock private PaymentCheckoutTokenCodec tokenCodec;
  @Mock private PaymentCheckoutSessionStore sessionStore;
  @Mock private PaymentService paymentService;
  @Mock private PaymentProviderResolver paymentProviderResolver;
  @Mock private PaymentProviderAdapter paymentProviderAdapter;

  private PaymentCheckoutService service;

  @BeforeEach
  void setUp() {
    PaymentCheckoutProperties properties = new PaymentCheckoutProperties();
    properties.setTtlSeconds(120);
    properties.setProvider("TICKET_WAR_SANDBOX");
    service =
        new PaymentCheckoutService(
            properties,
            paymentRepository,
            tokenCodec,
            sessionStore,
            paymentService,
            paymentProviderResolver,
            FIXED_CLOCK);
    lenient().when(paymentProviderAdapter.acceptsClientResult()).thenReturn(true);
  }

  @Test
  void prepare_shouldThrowUnauthorized_whenUserMissing() {
    BusinessException exception =
        assertThrows(
            BusinessException.class,
            () ->
                service.prepare(null, new PaymentCheckoutPrepareRequestDto(1L, List.of("pay_1"))));

    assertEquals(CommonErrorCode.UNAUTHORIZED, exception.getErrorCode());
  }

  @Test
  void prepare_shouldCreateCheckoutToken_whenRequestValid() {
    Payment payment = readyPayment("pay_1", 1L, 10L, 101L);
    PaymentCheckoutPrepareRequestDto request =
        new PaymentCheckoutPrepareRequestDto(10L, List.of("pay_1"), "EASY_PAY", "간편결제");

    when(paymentRepository.findByPaymentRequestIds(List.of("pay_1"))).thenReturn(List.of(payment));
    when(paymentProviderResolver.resolve("TICKET_WAR_SANDBOX")).thenReturn(paymentProviderAdapter);
    when(paymentProviderAdapter.providerCode()).thenReturn("TICKET_WAR_SANDBOX");
    when(paymentProviderAdapter.buildCheckoutUrl(
            any(),
            eq("checkout-token"),
            eq(10L),
            eq("TICKET_WAR_SANDBOX"),
            eq("EASY_PAY"),
            eq("간편결제")))
        .thenReturn(
            "http://localhost:5173/payments/checkout/sandbox?token=checkout-token&gameId=10&provider=TICKET_WAR_SANDBOX&method=EASY_PAY&methodLabel=%EA%B0%84%ED%8E%B8%EA%B2%B0%EC%A0%9C");
    when(tokenCodec.encode(any(PaymentCheckoutTokenPayload.class))).thenReturn("checkout-token");

    PaymentCheckoutPrepareResponseDto response = service.prepare(1L, request);

    assertEquals("checkout-token", response.checkoutToken());
    assertNotNull(response.expiresAt());
    assertEquals("TICKET_WAR_SANDBOX", response.provider());
    assertEquals(
        "http://localhost:5173/payments/checkout/sandbox?token=checkout-token&gameId=10&provider=TICKET_WAR_SANDBOX&method=EASY_PAY&methodLabel=%EA%B0%84%ED%8E%B8%EA%B2%B0%EC%A0%9C",
        response.checkoutUrl());
    assertEquals(
        "http://localhost:5173/payments/checkout?token=checkout-token&gameId=10&provider=TICKET_WAR_SANDBOX",
        response.callbackUrl());
    assertEquals(1, response.paymentRequestCount());
    assertEquals(120000, response.totalAmount());
    verify(sessionStore).registerSession(any(PaymentCheckoutTokenPayload.class));

    ArgumentCaptor<PaymentCheckoutTokenPayload> payloadCaptor =
        ArgumentCaptor.forClass(PaymentCheckoutTokenPayload.class);
    verify(tokenCodec).encode(payloadCaptor.capture());
    assertEquals(1L, payloadCaptor.getValue().userId());
    assertEquals(10L, payloadCaptor.getValue().gameId());
    assertEquals("TICKET_WAR_SANDBOX", payloadCaptor.getValue().provider());
    assertEquals(List.of("pay_1"), payloadCaptor.getValue().paymentRequestIds());
    assertEquals("EASY_PAY", payloadCaptor.getValue().paymentMethodType());
    assertEquals("간편결제", payloadCaptor.getValue().paymentMethodLabel());
    assertEquals(
        Instant.parse("2026-07-01T00:02:00Z").getEpochSecond(),
        payloadCaptor.getValue().expiresAtEpochSeconds());
  }

  @Test
  void prepare_shouldThrowWhenPaymentAlreadyFinalized() {
    Payment payment = readyPayment("pay_1", 1L, 10L, 101L);
    org.springframework.test.util.ReflectionTestUtils.setField(
        payment, "status", PaymentStatus.SUCCESS);
    PaymentCheckoutPrepareRequestDto request =
        new PaymentCheckoutPrepareRequestDto(10L, List.of("pay_1"));

    when(paymentRepository.findByPaymentRequestIds(List.of("pay_1"))).thenReturn(List.of(payment));

    BusinessException exception =
        assertThrows(BusinessException.class, () -> service.prepare(1L, request));

    assertEquals(PaymentErrorCode.PAYMENT_ALREADY_FINALIZED, exception.getErrorCode());
  }

  @Test
  void complete_shouldThrowUnauthorized_whenUserMissing() {
    BusinessException exception =
        assertThrows(
            BusinessException.class,
            () ->
                service.complete(
                    null,
                    new PaymentCheckoutCompleteRequestDto(
                        "token", "SUCCESS", null, null, null, null)));

    assertEquals(CommonErrorCode.UNAUTHORIZED, exception.getErrorCode());
  }

  @Test
  void complete_shouldApplyWebhookEvents_whenSessionValid() {
    PaymentCheckoutTokenPayload payload =
        new PaymentCheckoutTokenPayload(
            "jti-1",
            1L,
            10L,
            "TICKET_WAR_SANDBOX",
            List.of("pay_1", "pay_2"),
            "EASY_PAY",
            "간편결제",
            9999999999L,
            "v1");
    when(tokenCodec.decodeAndValidate("token")).thenReturn(payload);
    when(paymentProviderResolver.resolve("TICKET_WAR_SANDBOX")).thenReturn(paymentProviderAdapter);
    when(paymentProviderAdapter.resolveOutcome("SUCCESS", null))
        .thenReturn(PaymentCheckoutOutcome.SUCCESS);
    when(paymentProviderAdapter.normalizeReason(PaymentCheckoutOutcome.SUCCESS, null, null))
        .thenReturn(null);

    when(paymentService.applyWebhookEvent(
            eq("pay_1"),
            eq(PaymentWebhookEventType.PAYMENT_SUCCEEDED),
            eq(null),
            any(PaymentProviderMetadata.class)))
        .thenReturn(
            new PaymentService.WebhookApplyResult(
                new PaymentResultResponseDto(
                    "pay_1",
                    "SUCCESS",
                    ReservationStatus.CONFIRMED.name(),
                    "BOOKED",
                    OffsetDateTime.parse("2026-04-05T22:31:00+09:00")),
                true,
                null,
                1L,
                10L,
                101L));
    when(paymentService.applyWebhookEvent(
            eq("pay_2"),
            eq(PaymentWebhookEventType.PAYMENT_SUCCEEDED),
            eq(null),
            any(PaymentProviderMetadata.class)))
        .thenReturn(
            new PaymentService.WebhookApplyResult(
                new PaymentResultResponseDto(
                    "pay_2",
                    "SUCCESS",
                    ReservationStatus.CONFIRMED.name(),
                    "BOOKED",
                    OffsetDateTime.parse("2026-04-05T22:31:01+09:00")),
                true,
                null,
                1L,
                10L,
                102L));

    PaymentCheckoutCompleteResponseDto response =
        service.complete(
            1L,
            new PaymentCheckoutCompleteRequestDto(
                "token", "SUCCESS", "TICKET_WAR_SANDBOX", null, null, null));

    assertEquals("SUCCESS", response.checkoutResult());
    assertEquals(true, response.allApplied());
    assertEquals(2, response.appliedCount());
    assertEquals(2, response.payments().size());
    verify(sessionStore).consumeSession(payload);
    ArgumentCaptor<PaymentProviderMetadata> metadataCaptor =
        ArgumentCaptor.forClass(PaymentProviderMetadata.class);
    verify(paymentService)
        .applyWebhookEvent(
            eq("pay_1"),
            eq(PaymentWebhookEventType.PAYMENT_SUCCEEDED),
            eq(null),
            metadataCaptor.capture());
    assertEquals("EASY_PAY", metadataCaptor.getValue().paymentMethodType().name());
    assertEquals("간편결제", metadataCaptor.getValue().paymentMethodLabel());
  }

  @Test
  void complete_shouldReturnPartialResult_whenSomePaymentsFail() {
    PaymentCheckoutTokenPayload payload =
        new PaymentCheckoutTokenPayload(
            "jti-1", 1L, 10L, "TICKET_WAR_SANDBOX", List.of("pay_1", "pay_2"), 9999999999L, "v1");
    when(tokenCodec.decodeAndValidate("token")).thenReturn(payload);
    when(paymentProviderResolver.resolve("TICKET_WAR_SANDBOX")).thenReturn(paymentProviderAdapter);
    when(paymentProviderAdapter.resolveOutcome("FAIL", "FAILED"))
        .thenReturn(PaymentCheckoutOutcome.FAIL);
    when(paymentProviderAdapter.normalizeReason(
            PaymentCheckoutOutcome.FAIL, "사용자 카드 한도 초과", "tx_1"))
        .thenReturn("사용자 카드 한도 초과");

    when(paymentService.applyWebhookEvent(
            eq("pay_1"),
            eq(PaymentWebhookEventType.PAYMENT_FAILED),
            eq("사용자 카드 한도 초과"),
            any(PaymentProviderMetadata.class)))
        .thenThrow(new BusinessException(PaymentErrorCode.PAYMENT_NOT_FOUND));
    when(paymentService.applyWebhookEvent(
            eq("pay_2"),
            eq(PaymentWebhookEventType.PAYMENT_FAILED),
            eq("사용자 카드 한도 초과"),
            any(PaymentProviderMetadata.class)))
        .thenReturn(
            new PaymentService.WebhookApplyResult(
                new PaymentResultResponseDto(
                    "pay_2",
                    "FAILED",
                    "FAILED",
                    "AVAILABLE",
                    OffsetDateTime.parse("2026-04-05T22:31:01+09:00")),
                true,
                null,
                1L,
                10L,
                102L));

    PaymentCheckoutCompleteResponseDto response =
        service.complete(
            1L,
            new PaymentCheckoutCompleteRequestDto(
                "token", "FAIL", "TICKET_WAR_SANDBOX", "FAILED", "tx_1", "사용자 카드 한도 초과"));

    assertEquals("FAIL", response.checkoutResult());
    assertEquals(false, response.allApplied());
    assertEquals(1, response.appliedCount());
    assertEquals("PAYMENT_NOT_FOUND", response.payments().getFirst().ignoredReason());
  }

  @Test
  void complete_shouldThrowWhenProviderMismatch() {
    PaymentCheckoutTokenPayload payload =
        new PaymentCheckoutTokenPayload(
            "jti-1", 1L, 10L, "TICKET_WAR_SANDBOX", List.of("pay_1"), 9999999999L, "v1");
    when(tokenCodec.decodeAndValidate("token")).thenReturn(payload);

    BusinessException exception =
        assertThrows(
            BusinessException.class,
            () ->
                service.complete(
                    1L,
                    new PaymentCheckoutCompleteRequestDto(
                        "token", "SUCCESS", "OTHER_PROVIDER", null, null, null)));

    assertEquals(PaymentErrorCode.PAYMENT_CHECKOUT_INVALID_REQUEST, exception.getErrorCode());
  }

  @Test
  void complete_shouldResolveOutcomeFromProviderStatus_whenOutcomeMissing() {
    PaymentCheckoutTokenPayload payload =
        new PaymentCheckoutTokenPayload(
            "jti-2", 1L, 10L, "TICKET_WAR_SANDBOX", List.of("pay_1"), 9999999999L, "v1");
    when(tokenCodec.decodeAndValidate("token")).thenReturn(payload);
    when(paymentProviderResolver.resolve("TICKET_WAR_SANDBOX")).thenReturn(paymentProviderAdapter);
    when(paymentProviderAdapter.resolveOutcome(null, "PAID"))
        .thenReturn(PaymentCheckoutOutcome.SUCCESS);
    when(paymentProviderAdapter.normalizeReason(
            PaymentCheckoutOutcome.SUCCESS, null, "tx_approved"))
        .thenReturn(null);
    when(paymentService.applyWebhookEvent(
            eq("pay_1"),
            eq(PaymentWebhookEventType.PAYMENT_SUCCEEDED),
            eq(null),
            any(PaymentProviderMetadata.class)))
        .thenReturn(
            new PaymentService.WebhookApplyResult(
                new PaymentResultResponseDto(
                    "pay_1",
                    "SUCCESS",
                    ReservationStatus.CONFIRMED.name(),
                    "BOOKED",
                    OffsetDateTime.parse("2026-04-05T22:31:00+09:00")),
                true,
                null,
                1L,
                10L,
                101L));

    PaymentCheckoutCompleteResponseDto response =
        service.complete(
            1L,
            new PaymentCheckoutCompleteRequestDto(
                "token", null, "TICKET_WAR_SANDBOX", "PAID", "tx_approved", null));

    assertEquals("SUCCESS", response.checkoutResult());
    assertEquals(1, response.appliedCount());
  }

  @Test
  void complete_shouldRejectClientResult_whenProviderRequiresWebhookConfirmation() {
    PaymentCheckoutTokenPayload payload =
        new PaymentCheckoutTokenPayload(
            "jti-live", 1L, 10L, "TICKET_WAR_LIVE", List.of("pay_1"), 9999999999L, "v1");
    when(tokenCodec.decodeAndValidate("token")).thenReturn(payload);
    when(paymentProviderResolver.resolve("TICKET_WAR_LIVE")).thenReturn(paymentProviderAdapter);
    when(paymentProviderAdapter.acceptsClientResult()).thenReturn(false);

    BusinessException exception =
        assertThrows(
            BusinessException.class,
            () ->
                service.complete(
                    1L,
                    new PaymentCheckoutCompleteRequestDto(
                        "token", "SUCCESS", "TICKET_WAR_LIVE", "PAID", "tx-forged", null)));

    assertEquals(PaymentErrorCode.PAYMENT_PROVIDER_CONFIRMATION_REQUIRED, exception.getErrorCode());
    verifyNoInteractions(paymentService);
  }

  private Payment readyPayment(String paymentRequestId, Long userId, Long gameId, Long seatId) {
    var game = DomainFixtures.game(gameId);
    var seat = DomainFixtures.seat(seatId, game, com.ticketwar.backend.game.entity.SeatStatus.HELD);
    var reservation =
        DomainFixtures.reservation(
            1000L + seatId,
            userId,
            game,
            seat,
            ReservationStatus.PAYMENT_PENDING,
            NOW.plusMinutes(3));
    return DomainFixtures.payment(
        2000L + seatId,
        reservation,
        paymentRequestId,
        "idem-" + paymentRequestId,
        120000,
        PaymentStatus.READY);
  }
}

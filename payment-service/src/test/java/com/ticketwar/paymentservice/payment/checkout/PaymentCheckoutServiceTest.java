package com.ticketwar.paymentservice.payment.checkout;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ticketwar.paymentservice.payment.config.PaymentCheckoutProperties;
import com.ticketwar.paymentservice.payment.domain.PaymentStatus;
import com.ticketwar.paymentservice.payment.dto.PaymentWebhookResponseDto;
import com.ticketwar.paymentservice.payment.dto.PublicCheckoutCompleteRequestDto;
import com.ticketwar.paymentservice.payment.dto.PublicCheckoutPrepareRequestDto;
import com.ticketwar.paymentservice.payment.repository.PaymentCommandStore;
import com.ticketwar.paymentservice.payment.repository.PaymentRecord;
import com.ticketwar.paymentservice.payment.service.PaymentOperationService;
import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.server.ResponseStatusException;

@ExtendWith(MockitoExtension.class)
class PaymentCheckoutServiceTest {
  private static final Clock CLOCK =
      Clock.fixed(Instant.parse("2026-07-13T00:00:00Z"), ZoneOffset.UTC);

  @Mock private PaymentCommandStore paymentStore;
  @Mock private PaymentCheckoutTokenCodec tokenCodec;
  @Mock private PaymentCheckoutSessionStore sessionStore;
  @Mock private PaymentOperationService paymentOperationService;

  @Mock
  private com.ticketwar.paymentservice.payment.entry.PaymentEntryReservationClient reservations;

  private PaymentCheckoutProperties properties;
  private PaymentCheckoutService service;

  @BeforeEach
  void setUp() {
    properties = new PaymentCheckoutProperties();
    service =
        new PaymentCheckoutService(
            properties,
            paymentStore,
            tokenCodec,
            sessionStore,
            paymentOperationService,
            CLOCK,
            reservations);
  }

  @Test
  void prepare_shouldRegisterOwnedReadyPaymentsInRequestedOrder() {
    when(reservations.get(10L, 30L))
        .thenReturn(
            new com.ticketwar.paymentservice.payment.entry.PaymentEntryReservationClient
                .ReservationPrepareResponse(
                30L,
                10L,
                20L,
                40L,
                1000,
                "PAYMENT_PENDING",
                "HELD",
                OffsetDateTime.now(CLOCK).plusMinutes(3),
                "ONLINE",
                "GENERAL",
                "ADULT",
                "MOBILE_QR",
                null,
                false));
    PaymentRecord first = payment("pay-1", 10L, 1000);
    PaymentRecord second = payment("pay-2", 10L, 2000);
    when(paymentStore.findByPaymentRequestIds(List.of("pay-2", "pay-1")))
        .thenReturn(List.of(first, second));
    when(tokenCodec.encode(any())).thenReturn("signed-token");

    var response =
        service.prepare(
            10L,
            new PublicCheckoutPrepareRequestDto(20L, List.of("pay-2", "pay-1"), "CARD", "신용카드"));

    assertThat(response.checkoutToken()).isEqualTo("signed-token");
    assertThat(response.paymentRequestCount()).isEqualTo(2);
    assertThat(response.totalAmount()).isEqualTo(3000);
    assertThat(response.expiresAt()).isEqualTo(OffsetDateTime.now(CLOCK).plusMinutes(3));
    ArgumentCaptor<PaymentCheckoutTokenPayload> payloadCaptor =
        ArgumentCaptor.forClass(PaymentCheckoutTokenPayload.class);
    verify(sessionStore).register(payloadCaptor.capture(), eq(response.expiresAt()));
    assertThat(payloadCaptor.getValue().paymentRequestIds()).containsExactly("pay-2", "pay-1");
  }

  @Test
  void complete_shouldConsumeSessionAndApplyWebhook() {
    PaymentCheckoutTokenPayload payload =
        new PaymentCheckoutTokenPayload(
            "jti-1",
            10L,
            20L,
            "TICKET_WAR_SANDBOX",
            List.of("pay-1"),
            "CARD",
            "신용카드",
            Instant.now(CLOCK).plusSeconds(300).getEpochSecond(),
            "v1");
    when(tokenCodec.decodeAndValidate("token")).thenReturn(payload);
    when(paymentStore.findByPaymentRequestId("pay-1"))
        .thenReturn(Optional.of(payment("pay-1", 10L, 1000)));
    when(paymentOperationService.handleWebhook(any(), eq("trace-1")))
        .thenReturn(
            new PaymentWebhookResponseDto(
                "event",
                "pay-1",
                "PAYMENT_SUCCEEDED",
                true,
                false,
                null,
                "SUCCESS",
                OffsetDateTime.now(CLOCK)));

    var response =
        service.complete(
            10L,
            new PublicCheckoutCompleteRequestDto(
                "token",
                "SUCCESS",
                "TICKET_WAR_SANDBOX",
                null,
                "tx-1",
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null),
            "trace-1");

    verify(sessionStore).consume(payload, OffsetDateTime.now(CLOCK));
    assertThat(response.allApplied()).isTrue();
    assertThat(response.payments())
        .singleElement()
        .satisfies(
            item -> {
              assertThat(item.paymentStatus()).isEqualTo("SUCCESS");
              assertThat(item.reservationStatus()).isEqualTo("PAYMENT_PENDING");
              assertThat(item.seatStatus()).isEqualTo("HELD");
              assertThat(item.reservationStatePending()).isTrue();
            });
  }

  @Test
  void complete_shouldHideTokenOwnedByAnotherUser() {
    PaymentCheckoutTokenPayload payload =
        new PaymentCheckoutTokenPayload(
            "jti-1",
            10L,
            20L,
            "TICKET_WAR_SANDBOX",
            List.of("pay-1"),
            null,
            null,
            Instant.now(CLOCK).plusSeconds(300).getEpochSecond(),
            "v1");
    when(tokenCodec.decodeAndValidate("token")).thenReturn(payload);

    assertThatThrownBy(
            () ->
                service.complete(
                    99L,
                    new PublicCheckoutCompleteRequestDto(
                        "token", "SUCCESS", null, null, null, null, null, null, null, null, null,
                        null, null),
                    "trace-1"))
        .isInstanceOf(ResponseStatusException.class)
        .hasMessageContaining("404 NOT_FOUND");
  }

  @Test
  void complete_shouldRejectClientConfirmationForLiveProvider() {
    PaymentCheckoutTokenPayload payload =
        new PaymentCheckoutTokenPayload(
            "jti-live",
            10L,
            20L,
            "REAL_PG",
            List.of("pay-1"),
            null,
            null,
            Instant.now(CLOCK).plusSeconds(300).getEpochSecond(),
            "v1");
    when(tokenCodec.decodeAndValidate("live-token")).thenReturn(payload);

    assertThatThrownBy(
            () ->
                service.complete(
                    10L,
                    new PublicCheckoutCompleteRequestDto(
                        "live-token",
                        "SUCCESS",
                        "REAL_PG",
                        null,
                        null,
                        null,
                        null,
                        null,
                        null,
                        null,
                        null,
                        null,
                        null),
                    "trace-live"))
        .isInstanceOf(ResponseStatusException.class)
        .hasMessageContaining("verified webhook");
  }

  private PaymentRecord payment(String requestId, Long userId, int amount) {
    return new PaymentRecord(
        1L,
        requestId,
        30L,
        20L,
        40L,
        userId,
        amount,
        PaymentStatus.READY,
        "TICKET_WAR_SANDBOX",
        null,
        "UNKNOWN",
        null,
        null,
        null,
        null,
        false,
        false,
        "ONLINE",
        OffsetDateTime.now(CLOCK).plusHours(1),
        false,
        OffsetDateTime.now(CLOCK),
        null);
  }
}

package com.ticketwar.paymentservice.payment.toss;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ticketwar.paymentservice.payment.checkout.*;
import com.ticketwar.paymentservice.payment.config.PaymentCheckoutProperties;
import com.ticketwar.paymentservice.payment.domain.PaymentStatus;
import com.ticketwar.paymentservice.payment.entry.PaymentEntryReservationClient;
import com.ticketwar.paymentservice.payment.repository.*;
import com.ticketwar.paymentservice.payment.service.PaymentOperationService;
import java.time.*;
import java.util.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class TossCheckoutServiceTest {
  @Mock TossApiClient client;
  @Mock TossOrderStore orders;
  @Mock PaymentCommandStore payments;
  @Mock PaymentOperationService operations;
  @Mock PaymentEntryReservationClient reservations;
  @Mock PaymentCheckoutTokenCodec tokens;
  @Mock PaymentCheckoutSessionStore sessions;
  private final Clock clock = Clock.fixed(Instant.parse("2026-10-12T00:00:00Z"), ZoneOffset.UTC);
  private TossCheckoutService service;
  private PaymentCheckoutTokenPayload payload;

  @BeforeEach
  void setup() {
    var properties = new TossProperties();
    properties.setClientKey("test_gck_unit");
    properties.setSecretKey("test_gsk_unit");
    service =
        new TossCheckoutService(
            properties,
            client,
            orders,
            payments,
            operations,
            reservations,
            tokens,
            sessions,
            new PaymentCheckoutProperties(),
            clock);
    payload =
        new PaymentCheckoutTokenPayload(
            "jti",
            1L,
            2L,
            "TOSS_PAYMENTS",
            List.of("pay1"),
            "CARD",
            "card",
            Instant.now(clock).plusSeconds(480).getEpochSecond(),
            "v1");
  }

  private TossOrderStore.Order order(String status) {
    return new TossOrderStore.Order(
        "tw_jti",
        "jti",
        1L,
        2L,
        12000,
        List.of("pay1"),
        "PAID".equals(status) ? "key" : null,
        status);
  }

  @Test
  void contextReusesExistingOrderForANewCheckoutToken() {
    when(tokens.decodeAndValidate("token")).thenReturn(payload);
    PaymentRecord payment = mock(PaymentRecord.class);
    when(payment.userId()).thenReturn(1L);
    when(payment.status()).thenReturn(PaymentStatus.READY);
    when(payment.amount()).thenReturn(12000);
    when(payments.findByPaymentRequestId("pay1")).thenReturn(Optional.of(payment));
    when(orders.orderIdForPayment("pay1")).thenReturn(Optional.of("tw_old"));
    var existing =
        new TossOrderStore.Order(
            "tw_old", "old_jti", 1L, 2L, 12000, List.of("pay1"), null, "READY");
    when(orders.find("tw_old", true)).thenReturn(Optional.of(existing));
    assertThat(service.context(1L, "token").orderId()).isEqualTo("tw_old");
    verify(orders).register(eq(existing), any());
    verify(orders).lockPayments(List.of("pay1"));
  }

  @Test
  void confirmRejectsChangedAmountWithoutCallingProvider() {
    when(tokens.decodeAndValidate("token")).thenReturn(payload);
    when(orders.find("tw_jti", true)).thenReturn(Optional.of(order("READY")));
    assertThatThrownBy(
            () ->
                service.confirm(
                    1L,
                    new TossCheckoutService.ConfirmRequest("token", "key", "tw_jti", 1),
                    "trace"))
        .hasMessageContaining("amount mismatch");
    verifyNoInteractions(client, operations);
  }

  @Test
  void confirmHidesOtherUsersOrder() {
    when(tokens.decodeAndValidate("token")).thenReturn(payload);
    assertThatThrownBy(
            () ->
                service.confirm(
                    99L,
                    new TossCheckoutService.ConfirmRequest("token", "key", "tw_jti", 12000),
                    "trace"))
        .hasMessageContaining("404");
    verifyNoInteractions(client, orders, operations);
  }

  @Test
  void confirmRecoversProviderApprovalWithoutDoubleCharging() throws Exception {
    when(tokens.decodeAndValidate("token")).thenReturn(payload);
    when(orders.find("tw_jti", true)).thenReturn(Optional.of(order("READY")));
    PaymentRecord payment = mock(PaymentRecord.class);
    when(payment.userId()).thenReturn(1L);
    when(payment.status()).thenReturn(PaymentStatus.READY);
    when(payment.reservationId()).thenReturn(3L);
    when(payments.findByPaymentRequestId("pay1")).thenReturn(Optional.of(payment));
    when(reservations.get(1L, 3L))
        .thenReturn(
            new PaymentEntryReservationClient.ReservationPrepareResponse(
                3L,
                1L,
                2L,
                4L,
                12000,
                "PAYMENT_PENDING",
                "HELD",
                OffsetDateTime.now(clock).plusMinutes(5),
                "ONLINE",
                "GENERAL",
                "ADULT",
                "MOBILE_QR",
                OffsetDateTime.now(clock).plusHours(1),
                false));
    when(client.lookup("key"))
        .thenReturn(
            new ObjectMapper()
                .readTree(
                    "{\"paymentKey\":\"key\",\"orderId\":\"tw_jti\",\"totalAmount\":12000,\"currency\":\"KRW\",\"status\":\"DONE\"}"));
    service.confirm(
        1L, new TossCheckoutService.ConfirmRequest("token", "key", "tw_jti", 12000), "trace");
    verify(client, never()).confirm(anyString(), anyString(), anyInt());
    verify(operations)
        .handleWebhook(argThat(r -> r.eventId().equals("toss-approved:tw_jti:pay1")), eq("trace"));
    verify(orders).mark(eq("tw_jti"), eq("key"), eq("PAID"), any());
  }

  @Test
  void cancelRejectsPartialOrderBeforeProviderCall() {
    PaymentRecord payment = mock(PaymentRecord.class);
    when(payment.userId()).thenReturn(1L);
    when(payments.findByPaymentRequestId("pay1")).thenReturn(Optional.of(payment));
    when(orders.orderIdForPayment("pay1")).thenReturn(Optional.of("tw_jti"));
    when(orders.find("tw_jti", true))
        .thenReturn(
            Optional.of(
                new TossOrderStore.Order(
                    "tw_jti", "jti", 1L, 2L, 24000, List.of("pay1", "pay2"), "key", "PAID")));
    assertThatThrownBy(() -> service.cancel(1L, List.of("pay1"), null, "trace"))
        .hasMessageContaining("in full");
    verifyNoInteractions(client, operations);
  }

  @Test
  void compensatesApprovedPaymentWhenHoldExpired() throws Exception {
    when(tokens.decodeAndValidate("token")).thenReturn(payload);
    when(orders.find("tw_jti", true)).thenReturn(Optional.of(order("READY")));
    PaymentRecord payment = mock(PaymentRecord.class);
    when(payment.userId()).thenReturn(1L);
    when(payment.status()).thenReturn(PaymentStatus.READY);
    when(payment.reservationId()).thenReturn(3L);
    when(payments.findByPaymentRequestId("pay1")).thenReturn(Optional.of(payment));
    when(reservations.get(1L, 3L))
        .thenReturn(
            new PaymentEntryReservationClient.ReservationPrepareResponse(
                3L,
                1L,
                2L,
                4L,
                12000,
                "EXPIRED",
                "AVAILABLE",
                OffsetDateTime.now(clock).minusMinutes(1),
                "ONLINE",
                "GENERAL",
                "ADULT",
                "MOBILE_QR",
                OffsetDateTime.now(clock).plusHours(1),
                false));
    var mapper = new ObjectMapper();
    when(client.lookup("key"))
        .thenReturn(
            mapper.readTree(
                "{\"paymentKey\":\"key\",\"orderId\":\"tw_jti\",\"totalAmount\":12000,\"currency\":\"KRW\",\"status\":\"DONE\"}"));
    when(client.cancel(eq("key"), eq("tw_jti"), anyString()))
        .thenReturn(
            mapper.readTree(
                "{\"paymentKey\":\"key\",\"orderId\":\"tw_jti\",\"totalAmount\":12000,\"currency\":\"KRW\",\"status\":\"CANCELED\",\"balanceAmount\":0}"));
    var response =
        service.confirm(
            1L, new TossCheckoutService.ConfirmRequest("token", "key", "tw_jti", 12000), "trace");
    assertThat(response.checkoutResult()).isEqualTo("CANCEL");
    verify(client, never()).confirm(anyString(), anyString(), anyInt());
    verify(orders).mark(eq("tw_jti"), eq("key"), eq("CANCELLED"), any());
    verify(operations)
        .handleWebhook(
            argThat(event -> event.eventType().equals("PAYMENT_CANCELLED")), eq("trace"));
  }

  @Test
  void ignoresWebhookForUnregisteredOrder() {
    when(orders.find("unknown", true)).thenReturn(Optional.empty());
    service.reconcileWebhook("unknown", "key", "trace");
    verifyNoInteractions(client, operations);
  }

  @Test
  void refusesLiveKeysInTestIntegration() {
    var properties = new TossProperties();
    properties.setClientKey("live_gck_unit");
    properties.setSecretKey("live_gsk_unit");
    assertThatThrownBy(properties::requireTestKeys).hasMessageContaining("test widget keys");
  }

  private com.fasterxml.jackson.databind.JsonNode provider(String status, int balance)
      throws Exception {
    return new ObjectMapper()
        .readTree(
            "{\"paymentKey\":\"key\",\"orderId\":\"tw_jti\",\"totalAmount\":12000,"
                + "\"currency\":\"KRW\",\"status\":\""
                + status
                + "\",\"balanceAmount\":"
                + balance
                + "}");
  }

  private void activeHold() {
    PaymentRecord payment = mock(PaymentRecord.class);
    when(payment.userId()).thenReturn(1L);
    when(payment.status()).thenReturn(PaymentStatus.READY);
    when(payment.reservationId()).thenReturn(3L);
    when(payments.findByPaymentRequestId("pay1")).thenReturn(Optional.of(payment));
    when(reservations.get(1L, 3L))
        .thenReturn(
            new PaymentEntryReservationClient.ReservationPrepareResponse(
                3L,
                1L,
                2L,
                4L,
                12000,
                "PAYMENT_PENDING",
                "HELD",
                OffsetDateTime.now(clock).plusMinutes(5),
                "ONLINE",
                "GENERAL",
                "ADULT",
                "MOBILE_QR",
                OffsetDateTime.now(clock).plusHours(1),
                false));
  }

  @Test
  void approvesAuthenticatedPaymentAndConsumesCheckoutSession() throws Exception {
    when(tokens.decodeAndValidate("token")).thenReturn(payload);
    when(orders.find("tw_jti", true)).thenReturn(Optional.of(order("READY")));
    activeHold();
    when(client.lookup("key")).thenReturn(provider("IN_PROGRESS", 12000));
    when(client.confirm("key", "tw_jti", 12000)).thenReturn(provider("DONE", 12000));
    service.confirm(
        1L, new TossCheckoutService.ConfirmRequest("token", "key", "tw_jti", 12000), "trace");
    verify(client).confirm("key", "tw_jti", 12000);
    verify(operations)
        .handleWebhook(argThat(e -> e.eventType().equals("PAYMENT_SUCCEEDED")), eq("trace"));
    verify(sessions).invalidateVerifiedOrder(eq("jti"), any());
    verify(orders).mark(eq("tw_jti"), eq("key"), eq("PAID"), any());
  }

  @Test
  void rejectsTerminalProviderStateWithoutTryingToApproveAgain() throws Exception {
    when(tokens.decodeAndValidate("token")).thenReturn(payload);
    when(orders.find("tw_jti", true)).thenReturn(Optional.of(order("READY")));
    activeHold();
    when(client.lookup("key")).thenReturn(provider("EXPIRED", 12000));
    assertThatThrownBy(
            () ->
                service.confirm(
                    1L,
                    new TossCheckoutService.ConfirmRequest("token", "key", "tw_jti", 12000),
                    "trace"))
        .hasMessageContaining("not awaiting approval");
    verify(client, never()).confirm(anyString(), anyString(), anyInt());
    verifyNoInteractions(operations, sessions);
  }

  @Test
  void sagaCompensationRefundsDespiteUserCancellationDeadline() throws Exception {
    var payment = mock(PaymentRecord.class);
    when(payment.userId()).thenReturn(1L);
    when(payment.status()).thenReturn(PaymentStatus.SUCCESS);
    when(payments.findByPaymentRequestId("pay1")).thenReturn(Optional.of(payment));
    when(orders.orderIdForPayment("pay1")).thenReturn(Optional.of("tw_jti"));
    when(orders.find("tw_jti", false)).thenReturn(Optional.of(order("PAID")));
    when(orders.find("tw_jti", true)).thenReturn(Optional.of(order("PAID")));
    when(client.lookup("key")).thenReturn(provider("DONE", 12000));
    when(client.cancel("key", "tw_jti", "Saga compensation")).thenReturn(provider("CANCELED", 0));
    service.compensate("pay1", "Saga compensation", "trace");
    var ordered = org.mockito.Mockito.inOrder(client, operations, orders);
    ordered.verify(client).cancel("key", "tw_jti", "Saga compensation");
    ordered.verify(operations).handleWebhook(any(), eq("trace"));
    ordered.verify(orders).mark(eq("tw_jti"), eq("key"), eq("CANCELLED"), any());
  }

  @Test
  void fullRefundPublishesCancellationAfterProviderVerification() throws Exception {
    PaymentRecord payment = mock(PaymentRecord.class);
    when(payment.userId()).thenReturn(1L);
    when(payment.status()).thenReturn(PaymentStatus.SUCCESS);
    when(payment.refundableUntil()).thenReturn(OffsetDateTime.now(clock).plusHours(1));
    when(payments.findByPaymentRequestId("pay1")).thenReturn(Optional.of(payment));
    when(orders.orderIdForPayment("pay1")).thenReturn(Optional.of("tw_jti"));
    when(orders.find("tw_jti", true)).thenReturn(Optional.of(order("PAID")));
    when(client.lookup("key")).thenReturn(provider("DONE", 12000));
    when(client.cancel("key", "tw_jti", "User cancellation")).thenReturn(provider("CANCELED", 0));
    service.cancel(1L, List.of("pay1"), "User cancellation", "trace");
    verify(operations)
        .handleWebhook(argThat(e -> e.eventId().equals("toss-cancelled:tw_jti:pay1")), eq("trace"));
    verify(orders).mark(eq("tw_jti"), eq("key"), eq("CANCELLED"), any());
  }

  @Test
  void webhookUsesProviderLookupBeforePublishingSuccess() throws Exception {
    when(orders.find("tw_jti", true)).thenReturn(Optional.of(order("READY")));
    activeHold();
    when(client.lookup("key")).thenReturn(provider("DONE", 12000));
    service.reconcileWebhook("tw_jti", "key", "trace");
    verify(operations)
        .handleWebhook(argThat(e -> e.eventId().equals("toss-approved:tw_jti:pay1")), eq("trace"));
    verify(sessions).invalidateVerifiedOrder(eq("jti"), any());
    verify(client, never()).confirm(anyString(), anyString(), anyInt());
  }
}

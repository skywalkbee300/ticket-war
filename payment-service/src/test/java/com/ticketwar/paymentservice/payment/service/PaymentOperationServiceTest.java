package com.ticketwar.paymentservice.payment.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ticketwar.paymentservice.payment.domain.PaymentStatus;
import com.ticketwar.paymentservice.payment.dto.PaymentOperationRequestDto;
import com.ticketwar.paymentservice.payment.dto.PaymentProviderMetadataDto;
import com.ticketwar.paymentservice.payment.dto.PaymentSnapshotUpsertRequestDto;
import com.ticketwar.paymentservice.payment.dto.PaymentWebhookRequestDto;
import com.ticketwar.paymentservice.payment.repository.PaymentCommandStore;
import com.ticketwar.paymentservice.payment.repository.PaymentRecord;
import com.ticketwar.paymentservice.payment.repository.PaymentUpdateCommand;
import com.ticketwar.paymentservice.saga.PaymentSagaStore;
import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class PaymentOperationServiceTest {

  private static final Clock FIXED_CLOCK =
      Clock.fixed(Instant.parse("2026-07-06T00:00:00Z"), ZoneOffset.UTC);

  @Mock private PaymentCommandStore paymentCommandStore;
  @Mock private PaymentSagaStore paymentSagaStore;

  private PaymentOperationService service;

  @BeforeEach
  void setUp() {
    service =
        new PaymentOperationService(
            paymentCommandStore,
            paymentSagaStore,
            new ObjectMapper().findAndRegisterModules(),
            FIXED_CLOCK);
  }

  @Test
  void succeed_shouldMarkReadyPaymentSuccessAndPublishEvent() {
    PaymentRecord ready = payment(PaymentStatus.READY, null);
    PaymentRecord success = payment(PaymentStatus.SUCCESS, now(), "pg-1", "CARD");
    when(paymentCommandStore.findByPaymentRequestIdForUpdate("pay_1"))
        .thenReturn(Optional.of(ready));
    when(paymentCommandStore.updatePayment(eq("pay_1"), any(PaymentUpdateCommand.class)))
        .thenReturn(success);

    var response =
        service.succeed(
            "pay_1",
            new PaymentOperationRequestDto(
                "evt-1",
                null,
                new PaymentProviderMetadataDto(
                    "TICKET_WAR_LIVE", "pg-1", "CARD", "신용카드", null, null, null, null, null)),
            "trace-1");

    assertThat(response.applied()).isTrue();
    assertThat(response.status()).isEqualTo("SUCCESS");

    ArgumentCaptor<PaymentUpdateCommand> updateCaptor =
        ArgumentCaptor.forClass(PaymentUpdateCommand.class);
    verify(paymentCommandStore).updatePayment(eq("pay_1"), updateCaptor.capture());
    assertThat(updateCaptor.getValue().status()).isEqualTo(PaymentStatus.SUCCESS);
    assertThat(updateCaptor.getValue().providerCode()).isEqualTo("TICKET_WAR_LIVE");
    assertThat(updateCaptor.getValue().paymentMethodType()).isEqualTo("CARD");
    assertThat(updateCaptor.getValue().receiptNumber()).isEqualTo("TW-pay_1");
    assertThat(updateCaptor.getValue().supplyAmount()).isEqualTo(10909);
    assertThat(updateCaptor.getValue().vatAmount()).isEqualTo(1091);

    ArgumentCaptor<String> payloadCaptor = ArgumentCaptor.forClass(String.class);
    verify(paymentCommandStore)
        .insertDomainEvent(
            any(String.class),
            eq("payment.succeeded.v1"),
            eq(1),
            eq("pay_1"),
            eq("payment:pay_1:succeeded:v1"),
            payloadCaptor.capture(),
            eq(now()));
    assertThat(payloadCaptor.getValue())
        .contains("trace-1", "payment.succeeded.v1", "pg-1", "CARD");
    verify(paymentSagaStore).start(success, now());
  }

  @Test
  void succeedForUser_shouldRequireOwnerAndReturnPublicContract() {
    PaymentRecord ready = payment(PaymentStatus.READY, null);
    PaymentRecord success = payment(PaymentStatus.SUCCESS, now());
    when(paymentCommandStore.findByPaymentRequestId("pay_1")).thenReturn(Optional.of(ready));
    when(paymentCommandStore.findByPaymentRequestIdForUpdate("pay_1"))
        .thenReturn(Optional.of(ready));
    when(paymentCommandStore.updatePayment(eq("pay_1"), any(PaymentUpdateCommand.class)))
        .thenReturn(success);

    var response = service.succeedForUser(50L, "pay_1", "trace-public");

    assertThat(response.paymentStatus()).isEqualTo("SUCCESS");
    assertThat(response.reservationStatus()).isEqualTo("CONFIRMED");
    assertThat(response.seatStatus()).isEqualTo("BOOKED");
  }

  @Test
  void succeedForUser_shouldHidePaymentOwnedByAnotherUser() {
    when(paymentCommandStore.findByPaymentRequestId("pay_1"))
        .thenReturn(Optional.of(payment(PaymentStatus.READY, null)));

    assertThatThrownBy(() -> service.succeedForUser(999L, "pay_1", "trace-public"))
        .isInstanceOf(org.springframework.web.server.ResponseStatusException.class)
        .hasMessageContaining("Payment not found");

    verify(paymentCommandStore, never()).findByPaymentRequestIdForUpdate(any());
  }

  @Test
  void syncSnapshot_shouldCreateIndependentPaymentProjection() {
    PaymentRecord ready = payment(PaymentStatus.READY, null);
    PaymentSnapshotUpsertRequestDto request =
        new PaymentSnapshotUpsertRequestDto(
            10L,
            "pay_1",
            20L,
            30L,
            40L,
            50L,
            12000,
            "READY",
            null,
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
            "GENERAL",
            now().plusHours(1),
            false,
            now().minusMinutes(1),
            null);
    when(paymentCommandStore.upsertSnapshot(request, now())).thenReturn(ready);

    var response = service.syncSnapshot(request);

    assertThat(response.paymentRequestId()).isEqualTo("pay_1");
    assertThat(response.status()).isEqualTo("READY");
    verify(paymentCommandStore).upsertSnapshot(request, now());
  }

  @Test
  void syncSnapshot_shouldRejectUnknownStatusBeforePersisting() {
    PaymentSnapshotUpsertRequestDto request =
        new PaymentSnapshotUpsertRequestDto(
            10L,
            "pay_1",
            20L,
            30L,
            40L,
            50L,
            12000,
            "NOT_A_STATUS",
            null,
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
            "GENERAL",
            now().plusHours(1),
            false,
            now().minusMinutes(1),
            null);

    assertThatThrownBy(() -> service.syncSnapshot(request))
        .isInstanceOf(org.springframework.web.server.ResponseStatusException.class)
        .hasMessageContaining("Unsupported payment status");
    verify(paymentCommandStore, never()).upsertSnapshot(any(), any());
  }

  @Test
  void getReceipt_shouldReturnOwnedPaymentWithoutCrossUserDisclosure() {
    PaymentRecord success = payment(PaymentStatus.SUCCESS, now(), "pg-1", "CARD");
    when(paymentCommandStore.findByPaymentRequestId("pay_1")).thenReturn(Optional.of(success));

    var receipt = service.getReceipt(50L, "pay_1");

    assertThat(receipt.paymentRequestId()).isEqualTo("pay_1");
    assertThat(receipt.paymentStatus()).isEqualTo("SUCCESS");
    assertThat(receipt.providerTransactionId()).isEqualTo("pg-1");

    assertThatThrownBy(() -> service.getReceipt(51L, "pay_1"))
        .isInstanceOf(org.springframework.web.server.ResponseStatusException.class)
        .hasMessageContaining("Payment not found");
  }

  @Test
  void succeed_shouldIgnoreAlreadySuccessfulPayment() {
    PaymentRecord success = payment(PaymentStatus.SUCCESS, now());
    when(paymentCommandStore.findByPaymentRequestIdForUpdate("pay_1"))
        .thenReturn(Optional.of(success));

    var response = service.succeed("pay_1", null, "trace-1");

    assertThat(response.applied()).isFalse();
    assertThat(response.ignoredReason()).isEqualTo("ALREADY_SUCCESS");
    verify(paymentCommandStore, never()).updatePayment(any(), any());
    verify(paymentCommandStore, never())
        .insertDomainEvent(any(), any(), any(Integer.class), any(), any(), any(), any());
  }

  @Test
  void cancel_shouldPublishRefundEventWhenSuccessPaymentCancelled() {
    PaymentRecord success = payment(PaymentStatus.SUCCESS, now());
    PaymentRecord cancelled = payment(PaymentStatus.CANCELLED, now());
    when(paymentCommandStore.findByPaymentRequestIdForUpdate("pay_1"))
        .thenReturn(Optional.of(success));
    when(paymentCommandStore.updatePayment(eq("pay_1"), any(PaymentUpdateCommand.class)))
        .thenReturn(cancelled);

    var response =
        service.cancel("pay_1", new PaymentOperationRequestDto(null, "환불", null), "trace-2");

    assertThat(response.applied()).isTrue();
    assertThat(response.status()).isEqualTo("CANCELLED");
    verify(paymentCommandStore)
        .insertDomainEvent(
            any(String.class),
            eq("payment.refund.completed.v1"),
            eq(1),
            eq("pay_1"),
            eq("payment:pay_1:refund-completed:v1"),
            any(String.class),
            eq(now()));
    verify(paymentSagaStore).markCompensated("pay_1", now());
  }

  @Test
  void cancelForUser_shouldRejectSuccessfulPaymentAfterRefundDeadline() {
    PaymentRecord expired = payment(PaymentStatus.SUCCESS, now(), now().minusSeconds(1), false);
    when(paymentCommandStore.findByPaymentRequestId("pay_1")).thenReturn(Optional.of(expired));

    assertThatThrownBy(() -> service.cancelForUser(50L, "pay_1", "환불", "trace-2"))
        .isInstanceOf(org.springframework.web.server.ResponseStatusException.class)
        .hasMessageContaining("refund deadline passed");

    verify(paymentCommandStore, never()).findByPaymentRequestIdForUpdate(any());
  }

  @Test
  void cancelForUser_shouldRejectSettledSuccessfulPayment() {
    PaymentRecord settled = payment(PaymentStatus.SUCCESS, now(), now().plusHours(1), true);
    when(paymentCommandStore.findByPaymentRequestId("pay_1")).thenReturn(Optional.of(settled));

    assertThatThrownBy(() -> service.cancelForUser(50L, "pay_1", "환불", "trace-2"))
        .isInstanceOf(org.springframework.web.server.ResponseStatusException.class)
        .hasMessageContaining("settled payment");
  }

  @Test
  void getRefundablePayments_shouldReturnOnlyStoreApprovedPayments() {
    PaymentRecord refundable = payment(PaymentStatus.SUCCESS, now());
    when(paymentCommandStore.findRefundableByUser(50L, 30L, now()))
        .thenReturn(java.util.List.of(refundable));

    var response = service.getRefundablePayments(50L, 30L);

    assertThat(response.payments()).hasSize(1);
    assertThat(response.payments().getFirst().paymentRequestId()).isEqualTo("pay_1");
    assertThat(response.payments().getFirst().refundableUntil()).isEqualTo(now().plusHours(1));
  }

  @Test
  void handleWebhook_shouldReturnDuplicateWhenEventAlreadyExists() {
    PaymentRecord success = payment(PaymentStatus.SUCCESS, now());
    when(paymentCommandStore.insertWebhookProcessingEvent(
            eq("webhook-1"), eq("pay_1"), eq("PAYMENT_SUCCEEDED"), eq(now())))
        .thenReturn(false);
    when(paymentCommandStore.findByPaymentRequestId("pay_1")).thenReturn(Optional.of(success));

    var response =
        service.handleWebhook(
            new PaymentWebhookRequestDto("webhook-1", "pay_1", "PAYMENT_SUCCEEDED", null, null),
            "trace-3");

    assertThat(response.duplicate()).isTrue();
    assertThat(response.applied()).isFalse();
    assertThat(response.ignoredReason()).isEqualTo("DUPLICATE_EVENT");
    verify(paymentCommandStore, never()).updatePayment(any(), any());
  }

  @Test
  void handleWebhook_shouldMarkFailedReadyPaymentAndCompleteWebhookLedger() {
    PaymentRecord ready = payment(PaymentStatus.READY, null);
    PaymentRecord failed = payment(PaymentStatus.FAILED, now());
    when(paymentCommandStore.insertWebhookProcessingEvent(
            eq("webhook-1"), eq("pay_1"), eq("PAYMENT_FAILED"), eq(now())))
        .thenReturn(true);
    when(paymentCommandStore.findByPaymentRequestIdForUpdate("pay_1"))
        .thenReturn(Optional.of(ready));
    when(paymentCommandStore.updatePayment(eq("pay_1"), any(PaymentUpdateCommand.class)))
        .thenReturn(failed);

    var response =
        service.handleWebhook(
            new PaymentWebhookRequestDto("webhook-1", "pay_1", "PAYMENT_FAILED", "실패", null),
            "trace-4");

    assertThat(response.applied()).isTrue();
    assertThat(response.paymentStatus()).isEqualTo("FAILED");
    verify(paymentCommandStore).markWebhookProcessed("webhook-1", now(), null);
    verify(paymentCommandStore)
        .insertDomainEvent(
            any(String.class),
            eq("payment.failed.v1"),
            eq(1),
            eq("pay_1"),
            eq("payment:pay_1:failed:v1"),
            any(String.class),
            eq(now()));
  }

  private PaymentRecord payment(PaymentStatus status, OffsetDateTime respondedAt) {
    return payment(status, respondedAt, null, "UNKNOWN");
  }

  private PaymentRecord payment(
      PaymentStatus status,
      OffsetDateTime respondedAt,
      String providerTransactionId,
      String paymentMethodType) {
    return payment(
        status, respondedAt, now().plusHours(1), false, providerTransactionId, paymentMethodType);
  }

  private PaymentRecord payment(
      PaymentStatus status,
      OffsetDateTime respondedAt,
      OffsetDateTime refundableUntil,
      boolean settlementClosed) {
    return payment(status, respondedAt, refundableUntil, settlementClosed, null, "UNKNOWN");
  }

  private PaymentRecord payment(
      PaymentStatus status,
      OffsetDateTime respondedAt,
      OffsetDateTime refundableUntil,
      boolean settlementClosed,
      String providerTransactionId,
      String paymentMethodType) {
    return new PaymentRecord(
        10L,
        "pay_1",
        20L,
        30L,
        40L,
        50L,
        12000,
        status,
        "TICKET_WAR_SANDBOX",
        providerTransactionId,
        paymentMethodType,
        null,
        null,
        null,
        null,
        false,
        false,
        "ONLINE",
        refundableUntil,
        settlementClosed,
        now().minusMinutes(1),
        respondedAt);
  }

  private OffsetDateTime now() {
    return OffsetDateTime.now(FIXED_CLOCK);
  }
}

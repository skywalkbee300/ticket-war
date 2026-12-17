package com.ticketwar.paymentservice.payment.entry;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ticketwar.paymentservice.payment.domain.PaymentStatus;
import com.ticketwar.paymentservice.payment.dto.PublicPaymentBatchEntryItemRequestDto;
import com.ticketwar.paymentservice.payment.dto.PublicPaymentBatchEntryRequestDto;
import com.ticketwar.paymentservice.payment.dto.PublicPaymentEntryRequestDto;
import com.ticketwar.paymentservice.payment.entry.PaymentEntryReservationClient.ReservationBatchPrepareResponse;
import com.ticketwar.paymentservice.payment.entry.PaymentEntryReservationClient.ReservationPrepareResponse;
import com.ticketwar.paymentservice.payment.repository.PaymentCommandStore;
import com.ticketwar.paymentservice.payment.repository.PaymentEntryCreateCommand;
import com.ticketwar.paymentservice.payment.repository.PaymentRecord;
import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.server.ResponseStatusException;

@ExtendWith(MockitoExtension.class)
class PaymentEntryServiceTest {

  private static final Clock CLOCK =
      Clock.fixed(Instant.parse("2026-07-13T00:00:00Z"), ZoneOffset.UTC);

  @Mock private PaymentCommandStore paymentCommandStore;
  @Mock private PaymentEntryReservationClient reservationClient;

  private PaymentEntryService service;

  @BeforeEach
  void setUp() {
    service = new PaymentEntryService(paymentCommandStore, reservationClient, CLOCK);
  }

  @Test
  void entryHeldBatch_shouldResaveChangedOptionsWithoutCreatingAnotherPayment() {
    var existing = payment("pay_1", 20L, 30L, 40L, 50L);
    when(paymentCommandStore.findByIdempotencyKey("entry-1")).thenReturn(Optional.of(existing));
    when(reservationClient.prepareHeldBatch(any()))
        .thenReturn(
            new ReservationBatchPrepareResponse(List.of(reservation(20L, 30L, 40L, 50L, 12000))));
    var request =
        new PublicPaymentBatchEntryRequestDto(
            30L,
            List.of(
                new PublicPaymentBatchEntryItemRequestDto(
                    40L, 12000, "entry-1", "YOUTH", null, "PAPER_PICKUP", 20L)));

    var response = service.entryHeldBatch(50L, request);

    assertThat(response.payments().getFirst().paymentRequestId()).isEqualTo("pay_1");
    var captor =
        org.mockito.ArgumentCaptor.forClass(
            PaymentEntryReservationClient.ReservationBatchPrepareRequest.class);
    verify(reservationClient).prepareHeldBatch(captor.capture());
    assertThat(captor.getValue().items().getFirst().ticketType()).isEqualTo("YOUTH");
    assertThat(captor.getValue().items().getFirst().deliveryMethod()).isEqualTo("PAPER_PICKUP");
    verify(paymentCommandStore, never()).insertEntry(any());
    verify(reservationClient, never()).prepareBatch(any());
  }

  @Test
  void entryHeldBatch_shouldKeepExistingHoldWhenOptionValidationFails() {
    when(paymentCommandStore.findByIdempotencyKey("entry-1"))
        .thenReturn(Optional.of(payment("pay_1", 20L, 30L, 40L, 50L)));
    when(reservationClient.prepareHeldBatch(any()))
        .thenThrow(
            new ResponseStatusException(
                org.springframework.http.HttpStatus.CONFLICT, "Invalid coupon"));
    assertThatThrownBy(
            () ->
                service.entryHeldBatch(
                    50L,
                    new PublicPaymentBatchEntryRequestDto(
                        30L,
                        List.of(
                            new PublicPaymentBatchEntryItemRequestDto(
                                40L, 12000, "entry-1", "ADULT", "INVALID", "MOBILE_QR", 20L)))))
        .isInstanceOf(ResponseStatusException.class);
    verify(reservationClient, never()).release(any(), any());
    verify(paymentCommandStore, never()).insertEntry(any());
  }

  @Test
  void entryHeldBatch_shouldRejectEditingSuccessfulPayment() {
    when(paymentCommandStore.findByIdempotencyKey("entry-1"))
        .thenReturn(Optional.of(payment("pay_1", 20L, 30L, 40L, 50L, PaymentStatus.SUCCESS)));
    assertThatThrownBy(
            () ->
                service.entryHeldBatch(
                    50L,
                    new PublicPaymentBatchEntryRequestDto(
                        30L,
                        List.of(
                            new PublicPaymentBatchEntryItemRequestDto(
                                40L, 12000, "entry-1", "YOUTH", null, "PAPER_PICKUP", 20L)))))
        .isInstanceOf(ResponseStatusException.class)
        .hasMessageContaining("no longer editable");
    verify(reservationClient, never()).prepareHeldBatch(any());
  }

  @Test
  void entry_shouldPrepareReservationAndOwnPaymentCreation() {
    var request = request(30L, 40L, 12000, "entry-1");
    var reservation = reservation(20L, 30L, 40L, 50L, 12000);
    when(paymentCommandStore.findByIdempotencyKey("entry-1")).thenReturn(Optional.empty());
    when(reservationClient.prepare(any())).thenReturn(reservation);
    when(paymentCommandStore.insertEntry(any())).thenReturn(payment("pay_1", 20L, 30L, 40L, 50L));

    var response = service.entry(50L, request);

    assertThat(response.paymentRequestId()).isEqualTo("pay_1");
    assertThat(response.reservationId()).isEqualTo(20L);
    assertThat(response.holdExpiresAt()).isEqualTo(reservation.holdExpiresAt());
    verify(paymentCommandStore).lockIdempotencyKey("entry-1");
    verify(paymentCommandStore).insertEntry(any(PaymentEntryCreateCommand.class));
  }

  @Test
  void entry_shouldReturnExistingPaymentWithoutCreatingAnotherHold() {
    var existing = payment("pay_1", 20L, 30L, 40L, 50L);
    when(paymentCommandStore.findByIdempotencyKey("entry-1")).thenReturn(Optional.of(existing));
    when(reservationClient.get(50L, 20L)).thenReturn(reservation(20L, 30L, 40L, 50L, 12000));

    var response = service.entry(50L, request(30L, 40L, 12000, " entry-1 "));

    assertThat(response.paymentRequestId()).isEqualTo("pay_1");
    verify(reservationClient, never()).prepare(any());
    verify(paymentCommandStore, never()).insertEntry(any());
  }

  @Test
  void entry_shouldRejectReusedIdempotencyKeyForDifferentSeat() {
    when(paymentCommandStore.findByIdempotencyKey("entry-1"))
        .thenReturn(Optional.of(payment("pay_1", 20L, 30L, 40L, 50L)));

    assertThatThrownBy(() -> service.entry(50L, request(30L, 41L, 12000, "entry-1")))
        .isInstanceOf(ResponseStatusException.class)
        .hasMessageContaining("another payment request");

    verify(reservationClient, never()).prepare(any());
  }

  @Test
  void entry_shouldReleasePreparedHoldWhenResponseDoesNotMatchRequest() {
    when(paymentCommandStore.findByIdempotencyKey("entry-1")).thenReturn(Optional.empty());
    when(reservationClient.prepare(any())).thenReturn(reservation(20L, 30L, 999L, 50L, 12000));

    assertThatThrownBy(() -> service.entry(50L, request(30L, 40L, 12000, "entry-1")))
        .isInstanceOf(ResponseStatusException.class)
        .hasMessageContaining("did not match");

    verify(reservationClient).release(50L, List.of(20L));
    verify(paymentCommandStore, never()).insertEntry(any());
  }

  @Test
  void entryBatch_shouldReleaseEveryPreparedHoldWhenPaymentInsertFails() {
    var first = item(40L, 12000, "entry-1");
    var second = item(41L, 13000, "entry-2");
    when(paymentCommandStore.findByIdempotencyKey("entry-1")).thenReturn(Optional.empty());
    when(paymentCommandStore.findByIdempotencyKey("entry-2")).thenReturn(Optional.empty());
    when(reservationClient.prepareBatch(any()))
        .thenReturn(
            new ReservationBatchPrepareResponse(
                List.of(
                    reservation(20L, 30L, 40L, 50L, 12000),
                    reservation(21L, 30L, 41L, 50L, 13000))));
    when(paymentCommandStore.insertEntry(any()))
        .thenReturn(payment("pay_1", 20L, 30L, 40L, 50L))
        .thenThrow(new IllegalStateException("database failure"));

    assertThatThrownBy(
            () ->
                service.entryBatch(
                    50L, new PublicPaymentBatchEntryRequestDto(30L, List.of(first, second))))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("database failure");

    verify(reservationClient).release(50L, List.of(20L, 21L));
  }

  @Test
  void entryBatch_shouldRejectDuplicateSeatsBeforeCallingReservationService() {
    var first = item(40L, 12000, "entry-1");
    var second = item(40L, 12000, "entry-2");

    assertThatThrownBy(
            () ->
                service.entryBatch(
                    50L, new PublicPaymentBatchEntryRequestDto(30L, List.of(first, second))))
        .isInstanceOf(ResponseStatusException.class)
        .hasMessageContaining("Duplicate seatId");

    verify(reservationClient, never()).prepareBatch(any());
  }

  private PublicPaymentEntryRequestDto request(
      Long gameId, Long seatId, Integer amount, String idempotencyKey) {
    return new PublicPaymentEntryRequestDto(
        gameId, seatId, amount, idempotencyKey, "ADULT", null, "MOBILE_QR");
  }

  private PublicPaymentBatchEntryItemRequestDto item(
      Long seatId, Integer amount, String idempotencyKey) {
    return new PublicPaymentBatchEntryItemRequestDto(
        seatId, amount, idempotencyKey, "ADULT", null, "MOBILE_QR");
  }

  private ReservationPrepareResponse reservation(
      Long reservationId, Long gameId, Long seatId, Long userId, Integer amount) {
    return new ReservationPrepareResponse(
        reservationId,
        userId,
        gameId,
        seatId,
        amount,
        "PAYMENT_PENDING",
        "HELD",
        OffsetDateTime.now(CLOCK).plusMinutes(8),
        "ONLINE",
        "GENERAL",
        "ADULT",
        "MOBILE_QR",
        OffsetDateTime.now(CLOCK).plusDays(1),
        false);
  }

  private PaymentRecord payment(
      String paymentRequestId, Long reservationId, Long gameId, Long seatId, Long userId) {
    return payment(paymentRequestId, reservationId, gameId, seatId, userId, PaymentStatus.READY);
  }

  private PaymentRecord payment(
      String paymentRequestId,
      Long reservationId,
      Long gameId,
      Long seatId,
      Long userId,
      PaymentStatus status) {
    return new PaymentRecord(
        10L,
        paymentRequestId,
        reservationId,
        gameId,
        seatId,
        userId,
        seatId.equals(41L) ? 13000 : 12000,
        status,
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
        OffsetDateTime.now(CLOCK).plusDays(1),
        false,
        OffsetDateTime.now(CLOCK),
        null);
  }
}

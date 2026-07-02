package com.ticketwar.backend.payment.entity;

import static com.ticketwar.backend.support.DomainFixtures.game;
import static com.ticketwar.backend.support.DomainFixtures.reservation;
import static com.ticketwar.backend.support.DomainFixtures.seat;
import static org.assertj.core.api.Assertions.assertThat;

import com.ticketwar.backend.game.entity.SeatStatus;
import com.ticketwar.backend.reservation.entity.ReservationStatus;
import java.time.OffsetDateTime;
import org.junit.jupiter.api.Test;

class PaymentTest {

  @Test
  void applyProviderMetadata_shouldNotClearExistingOptionalFlags_whenMetadataIsEmpty() {
    var game = game(1L);
    var reservation =
        reservation(
            1L,
            10L,
            game,
            seat(101L, game, SeatStatus.HELD),
            ReservationStatus.PAYMENT_PENDING,
            OffsetDateTime.now().plusMinutes(5));
    var payment = new Payment(reservation, "pay_1", "idem_1", 120000);

    payment.applyProviderMetadata(
        new PaymentProviderMetadata(
            "TICKET_WAR_LIVE",
            "tx_1",
            PaymentMethodType.CARD,
            "신용카드",
            "rcpt_1",
            109091,
            10909,
            true,
            true));
    payment.applyProviderMetadata(PaymentProviderMetadata.empty());

    assertThat(payment.getProviderTransactionId()).isEqualTo("tx_1");
    assertThat(payment.getPaymentMethodType()).isEqualTo(PaymentMethodType.CARD);
    assertThat(payment.isCashReceiptRequested()).isTrue();
    assertThat(payment.isTaxInvoiceRequested()).isTrue();
  }
}

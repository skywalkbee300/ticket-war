package com.ticketwar.backend.reporting.service;

import static com.ticketwar.backend.support.DomainFixtures.game;
import static com.ticketwar.backend.support.DomainFixtures.payment;
import static com.ticketwar.backend.support.DomainFixtures.reservation;
import static com.ticketwar.backend.support.DomainFixtures.seat;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import com.ticketwar.backend.game.entity.Game;
import com.ticketwar.backend.game.entity.SeatStatus;
import com.ticketwar.backend.payment.entity.Payment;
import com.ticketwar.backend.payment.entity.PaymentMethodType;
import com.ticketwar.backend.payment.entity.PaymentProviderMetadata;
import com.ticketwar.backend.payment.entity.PaymentStatus;
import com.ticketwar.backend.payment.repository.PaymentRepository;
import com.ticketwar.backend.reporting.dto.AdminPaymentReconciliationRequestDto;
import com.ticketwar.backend.reporting.dto.AdminPgTransactionDto;
import com.ticketwar.backend.reservation.entity.ReservationStatus;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class AdminPaymentReconciliationServiceTest {

  @Mock private PaymentRepository paymentRepository;

  @InjectMocks private AdminPaymentReconciliationService service;

  @Test
  void reconcile_shouldClassifyMatchedAndMismatchRows() {
    Game game = game(1L);
    Payment matched =
        payment(
            1L,
            reservation(
                1L,
                10L,
                game,
                seat(1L, game, SeatStatus.BOOKED),
                ReservationStatus.CONFIRMED,
                null),
            "pay_1",
            "idem_1",
            100000,
            PaymentStatus.SUCCESS);
    Payment missingProvider =
        payment(
            2L,
            reservation(
                2L,
                11L,
                game,
                seat(2L, game, SeatStatus.BOOKED),
                ReservationStatus.CONFIRMED,
                null),
            "pay_2",
            "idem_2",
            80000,
            PaymentStatus.CANCELLED);
    when(paymentRepository.findReconciliationPayments(1L, null, null))
        .thenReturn(List.of(matched, missingProvider));

    var response =
        service.reconcile(
            new AdminPaymentReconciliationRequestDto(
                1L,
                null,
                null,
                List.of(
                    new AdminPgTransactionDto("pay_1", "tx_1", "PAID", 100000, null),
                    new AdminPgTransactionDto("pay_unknown", "tx_2", "PAID", 90000, null))));

    assertThat(response.summary().matchedCount()).isEqualTo(1);
    assertThat(response.summary().missingInternalCount()).isEqualTo(1);
    assertThat(response.summary().missingProviderCount()).isEqualTo(1);
    assertThat(response.summary().totalIssueCount()).isEqualTo(2);
    assertThat(response.csvContent()).contains("MISSING_PROVIDER");
  }

  @Test
  void reconcile_shouldDetectTransactionAndPaymentMethodMismatch() {
    Game game = game(1L);
    Payment payment =
        payment(
            1L,
            reservation(
                1L,
                10L,
                game,
                seat(1L, game, SeatStatus.BOOKED),
                ReservationStatus.CONFIRMED,
                null),
            "pay_1",
            "idem_1",
            100000,
            PaymentStatus.SUCCESS);
    payment.applyProviderMetadata(
        new PaymentProviderMetadata(
            "TICKET_WAR_LIVE",
            "tx_internal",
            PaymentMethodType.CARD,
            "신용카드",
            "rcpt_1",
            90909,
            9091,
            false,
            false));
    when(paymentRepository.findReconciliationPayments(1L, null, null)).thenReturn(List.of(payment));

    var transactionMismatch =
        service.reconcile(
            new AdminPaymentReconciliationRequestDto(
                1L,
                null,
                null,
                List.of(
                    new AdminPgTransactionDto(
                        "pay_1", "tx_provider", "PAID", 100000, null, "CARD"))));

    assertThat(transactionMismatch.summary().transactionIdMismatchCount()).isEqualTo(1);

    var methodMismatch =
        service.reconcile(
            new AdminPaymentReconciliationRequestDto(
                1L,
                null,
                null,
                List.of(
                    new AdminPgTransactionDto(
                        "pay_1", "tx_internal", "PAID", 100000, null, "EASY_PAY"))));

    assertThat(methodMismatch.summary().paymentMethodMismatchCount()).isEqualTo(1);
    assertThat(methodMismatch.csvContent()).contains("PAYMENT_METHOD_MISMATCH");
  }
}

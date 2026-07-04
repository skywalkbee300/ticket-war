package com.ticketwar.backend.reporting.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import com.ticketwar.backend.booking.entity.BookingChannel;
import com.ticketwar.backend.game.entity.SeatGrade;
import com.ticketwar.backend.integration.reporting.ReportingReadPort;
import com.ticketwar.backend.integration.reporting.projection.ReportingPaymentMethodType;
import com.ticketwar.backend.integration.reporting.projection.ReportingPaymentSnapshot;
import com.ticketwar.backend.integration.reporting.projection.ReportingPaymentStatus;
import com.ticketwar.backend.reporting.dto.AdminPaymentReconciliationRequestDto;
import com.ticketwar.backend.reporting.dto.AdminPgTransactionDto;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class AdminPaymentReconciliationServiceTest {

  @Mock private ReportingReadPort reportingReadPort;

  @InjectMocks private AdminPaymentReconciliationService service;

  @Test
  void reconcile_shouldClassifyMatchedAndMismatchRows() {
    ReportingPaymentSnapshot matched =
        paymentSnapshot(
            "pay_1", null, ReportingPaymentStatus.SUCCESS, 100000, ReportingPaymentMethodType.CARD);
    ReportingPaymentSnapshot missingProvider =
        paymentSnapshot(
            "pay_2",
            null,
            ReportingPaymentStatus.CANCELLED,
            80000,
            ReportingPaymentMethodType.CARD);
    when(reportingReadPort.findReconciliationPayments(1L, null, null))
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
    ReportingPaymentSnapshot payment =
        paymentSnapshot(
            "pay_1",
            "tx_internal",
            ReportingPaymentStatus.SUCCESS,
            100000,
            ReportingPaymentMethodType.CARD);
    when(reportingReadPort.findReconciliationPayments(1L, null, null)).thenReturn(List.of(payment));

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

  private ReportingPaymentSnapshot paymentSnapshot(
      String paymentRequestId,
      String providerTransactionId,
      ReportingPaymentStatus status,
      int amount,
      ReportingPaymentMethodType paymentMethodType) {
    return new ReportingPaymentSnapshot(
        paymentRequestId,
        providerTransactionId,
        status,
        amount,
        paymentMethodType,
        BookingChannel.ONLINE,
        1L,
        SeatGrade.R);
  }
}

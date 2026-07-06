package com.ticketwar.reportingservice.reporting.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import com.ticketwar.reportingservice.common.BookingChannel;
import com.ticketwar.reportingservice.common.SeatGrade;
import com.ticketwar.reportingservice.reporting.dto.AdminPaymentReconciliationRequestDto;
import com.ticketwar.reportingservice.reporting.dto.AdminPgTransactionDto;
import com.ticketwar.reportingservice.reporting.port.ReportingReadPort;
import com.ticketwar.reportingservice.reporting.projection.ReportingPaymentMethodType;
import com.ticketwar.reportingservice.reporting.projection.ReportingPaymentSnapshot;
import com.ticketwar.reportingservice.reporting.projection.ReportingPaymentStatus;
import java.time.OffsetDateTime;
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
  void reconcile_shouldDetectMatchedAndMissingProviderPayments() {
    ReportingPaymentSnapshot internalPayment =
        new ReportingPaymentSnapshot(
            "pay-1",
            "pg-1",
            ReportingPaymentStatus.SUCCESS,
            12000,
            ReportingPaymentMethodType.CARD,
            BookingChannel.ONLINE,
            1L,
            SeatGrade.R);
    ReportingPaymentSnapshot missingProviderPayment =
        new ReportingPaymentSnapshot(
            "pay-2",
            "pg-2",
            ReportingPaymentStatus.SUCCESS,
            9000,
            ReportingPaymentMethodType.EASY_PAY,
            BookingChannel.ONLINE,
            1L,
            SeatGrade.S);
    when(reportingReadPort.findReconciliationPayments(1L, null, null))
        .thenReturn(List.of(internalPayment, missingProviderPayment));

    var response =
        service.reconcile(
            new AdminPaymentReconciliationRequestDto(
                1L,
                null,
                null,
                List.of(
                    new AdminPgTransactionDto(
                        "pay-1", "pg-1", "PAID", 12000, OffsetDateTime.now(), "CARD"))));

    assertThat(response.summary().matchedCount()).isEqualTo(1);
    assertThat(response.summary().missingProviderCount()).isEqualTo(1);
    assertThat(response.items())
        .extracting("result")
        .containsExactly("MATCHED", "MISSING_PROVIDER");
  }
}

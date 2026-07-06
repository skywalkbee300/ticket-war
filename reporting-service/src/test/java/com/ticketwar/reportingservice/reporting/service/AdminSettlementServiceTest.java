package com.ticketwar.reportingservice.reporting.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ticketwar.reportingservice.common.BookingChannel;
import com.ticketwar.reportingservice.common.GameStatus;
import com.ticketwar.reportingservice.common.SeatGrade;
import com.ticketwar.reportingservice.reporting.dto.AdminSettlementActionRequestDto;
import com.ticketwar.reportingservice.reporting.port.ReportingReadPort;
import com.ticketwar.reportingservice.reporting.projection.ReportingGameSnapshot;
import com.ticketwar.reportingservice.reporting.projection.ReportingPaymentMethodType;
import com.ticketwar.reportingservice.reporting.projection.ReportingPaymentSnapshot;
import com.ticketwar.reportingservice.reporting.projection.ReportingPaymentStatus;
import com.ticketwar.reportingservice.reporting.repository.ReportingSettlementRecord;
import com.ticketwar.reportingservice.reporting.repository.ReportingSettlementStore;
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
class AdminSettlementServiceTest {

  private static final Clock FIXED_CLOCK =
      Clock.fixed(Instant.parse("2026-07-06T00:00:00Z"), ZoneOffset.UTC);

  @Mock private ReportingReadPort reportingReadPort;
  @Mock private ReportingSettlementStore settlementStore;

  private AdminSettlementService service;

  @BeforeEach
  void setUp() {
    service = new AdminSettlementService(reportingReadPort, settlementStore, FIXED_CLOCK);
    when(reportingReadPort.findGameById(1L))
        .thenReturn(
            Optional.of(
                new ReportingGameSnapshot(
                    1L,
                    "홈",
                    "원정",
                    "테스트구장",
                    OffsetDateTime.now(FIXED_CLOCK).plusDays(1),
                    GameStatus.SCHEDULED)));
  }

  @Test
  void closeSettlement_shouldRejectWhenPendingPaymentExists() {
    when(reportingReadPort.findReconciliationPayments(1L, null, null))
        .thenReturn(
            List.of(
                new ReportingPaymentSnapshot(
                    "pay-1",
                    null,
                    ReportingPaymentStatus.READY,
                    12000,
                    ReportingPaymentMethodType.UNKNOWN,
                    BookingChannel.ONLINE,
                    1L,
                    SeatGrade.R)));
    when(settlementStore.upsertValidation(
            eq(1L), eq("BLOCKED"), eq(1), eq(0), any(String.class), any(OffsetDateTime.class)))
        .thenReturn(blockedSettlement());

    assertThatThrownBy(
            () ->
                service.closeSettlement(
                    9L, 1L, new AdminSettlementActionRequestDto("마감"), "trace-1"))
        .isInstanceOf(ResponseStatusException.class)
        .hasMessageContaining("400 BAD_REQUEST");

    verify(settlementStore, never()).close(any(), any(), any(), any());
  }

  @Test
  void closeSettlement_shouldCloseAndRecordAuditWhenValidationPasses() {
    when(reportingReadPort.findReconciliationPayments(1L, null, null))
        .thenReturn(
            List.of(
                new ReportingPaymentSnapshot(
                    "pay-1",
                    "pg-1",
                    ReportingPaymentStatus.SUCCESS,
                    12000,
                    ReportingPaymentMethodType.CARD,
                    BookingChannel.ONLINE,
                    1L,
                    SeatGrade.R)));
    when(settlementStore.upsertValidation(
            eq(1L), eq("PASS"), eq(0), eq(0), any(String.class), any(OffsetDateTime.class)))
        .thenReturn(passSettlement("OPEN"));
    when(settlementStore.close(eq(1L), eq(9L), eq("마감"), any(OffsetDateTime.class)))
        .thenReturn(passSettlement("CLOSED"));

    var response =
        service.closeSettlement(9L, 1L, new AdminSettlementActionRequestDto("마감"), "trace-1");

    assertThat(response.status()).isEqualTo("CLOSED");
    verify(settlementStore)
        .recordAuditLog(
            9L, "PAYMENT_ADMIN", "SETTLEMENT_CLOSED", "GAME", "1", "마감", "trace-1", now());
  }

  @Test
  void reopenSettlement_shouldReopenAndRecordAudit() {
    when(settlementStore.reopen(eq(1L), eq(9L), eq("재검증"), any(OffsetDateTime.class)))
        .thenReturn(reopenedSettlement());

    var response =
        service.reopenSettlement(9L, 1L, new AdminSettlementActionRequestDto("재검증"), "trace-2");

    assertThat(response.status()).isEqualTo("OPEN");
    assertThat(response.validationStatus()).isEqualTo("WARNING");
    verify(settlementStore)
        .recordAuditLog(
            9L, "PAYMENT_ADMIN", "SETTLEMENT_REOPENED", "GAME", "1", "재검증", "trace-2", now());
  }

  private ReportingSettlementRecord blockedSettlement() {
    return new ReportingSettlementRecord(
        1L,
        "OPEN",
        "BLOCKED",
        1,
        0,
        "정산 마감 전 해결해야 할 결제 이슈가 있습니다.",
        null,
        null,
        null,
        null,
        null,
        now());
  }

  private ReportingSettlementRecord passSettlement(String status) {
    return new ReportingSettlementRecord(
        1L, status, "PASS", 0, 0, "정산 마감 가능한 상태입니다.", 9L, now(), null, null, "마감", now());
  }

  private ReportingSettlementRecord reopenedSettlement() {
    return new ReportingSettlementRecord(
        1L, "OPEN", "WARNING", 0, 0, "정산 재검증이 필요합니다.", 9L, now(), 9L, now(), "재검증", now());
  }

  private OffsetDateTime now() {
    return OffsetDateTime.now(FIXED_CLOCK);
  }
}

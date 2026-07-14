package com.ticketwar.reservationservice.reservation.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ticketwar.reservationservice.reservation.domain.ReservationStatus;
import com.ticketwar.reservationservice.reservation.dto.PaymentEntryReservationRequestDto;
import com.ticketwar.reservationservice.reservation.dto.ReservationHoldResponseDto;
import com.ticketwar.reservationservice.reservation.repository.ReservationCommandStore;
import com.ticketwar.reservationservice.reservation.repository.ReservationGamePaymentPolicy;
import com.ticketwar.reservationservice.reservation.repository.ReservationRecord;
import java.time.OffsetDateTime;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class PaymentEntryReservationServiceTest {

  @Mock private ReservationHoldService reservationHoldService;
  @Mock private ReservationOperationService reservationOperationService;
  @Mock private ReservationCommandStore commandStore;

  private PaymentEntryReservationService service;

  @BeforeEach
  void setUp() {
    service =
        new PaymentEntryReservationService(
            reservationHoldService, reservationOperationService, commandStore);
  }

  @Test
  void prepare_shouldReturnReservationOwnedPaymentPolicySnapshot() {
    OffsetDateTime startsAt = OffsetDateTime.parse("2026-08-01T10:00:00Z");
    when(reservationHoldService.hold(eq(42L), any(), eq(null)))
        .thenReturn(
            new ReservationHoldResponseDto(
                900L,
                7L,
                101L,
                "HELD",
                startsAt.minusMinutes(20),
                12000,
                12000,
                0,
                "ADULT",
                null,
                null,
                0,
                "MOBILE_QR",
                "모바일 QR",
                "모바일 QR로 입장할 수 있습니다."));
    when(commandStore.findById(900L)).thenReturn(Optional.of(reservation()));
    when(commandStore.findGamePaymentPolicy(7L))
        .thenReturn(Optional.of(new ReservationGamePaymentPolicy(7L, startsAt, 30, true)));

    var response =
        service.prepare(
            new PaymentEntryReservationRequestDto(
                42L, 7L, 101L, 12000, "ADULT", null, "MOBILE_QR"));

    assertThat(response.reservationId()).isEqualTo(900L);
    assertThat(response.refundableUntil()).isEqualTo(startsAt.minusMinutes(30));
    assertThat(response.settlementClosed()).isTrue();
    verify(reservationOperationService).markPaymentPendingForUser(42L, 900L);
  }

  @Test
  void release_shouldDelegateEveryReservationToOwnedHoldRelease() {
    service.release(42L, java.util.List.of(900L, 901L), "trace-1");

    verify(reservationOperationService).releaseHoldForUser(42L, 900L, "trace-1");
    verify(reservationOperationService).releaseHoldForUser(42L, 901L, "trace-1");
  }

  private ReservationRecord reservation() {
    return new ReservationRecord(
        900L,
        42L,
        7L,
        101L,
        ReservationStatus.HOLDING,
        "HELD",
        OffsetDateTime.parse("2026-08-01T09:40:00Z"),
        null,
        null,
        null,
        "ONLINE",
        "GENERAL",
        12000,
        "ADULT",
        "MOBILE_QR");
  }
}

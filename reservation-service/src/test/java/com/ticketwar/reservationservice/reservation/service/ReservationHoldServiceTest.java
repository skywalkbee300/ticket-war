package com.ticketwar.reservationservice.reservation.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ticketwar.reservationservice.reservation.config.ReservationHoldProperties;
import com.ticketwar.reservationservice.reservation.domain.ReservationStatus;
import com.ticketwar.reservationservice.reservation.domain.SeatStatus;
import com.ticketwar.reservationservice.reservation.dto.ReservationHoldBatchRequestDto;
import com.ticketwar.reservationservice.reservation.dto.ReservationHoldRequestDto;
import com.ticketwar.reservationservice.reservation.repository.ReservationCommandStore;
import com.ticketwar.reservationservice.reservation.repository.ReservationRecord;
import com.ticketwar.reservationservice.reservation.repository.SeatCatalogRecord;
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
class ReservationHoldServiceTest {

  private static final Clock CLOCK =
      Clock.fixed(Instant.parse("2026-07-13T10:00:00Z"), ZoneOffset.UTC);

  @Mock private ReservationCommandStore commandStore;
  @Mock private ReservationHoldLockService lockService;

  private ReservationHoldService service;

  @BeforeEach
  void setUp() {
    ReservationHoldProperties properties = new ReservationHoldProperties();
    properties.setSeconds(480);
    properties.setMaxPerUser(2);
    service =
        new ReservationHoldService(
            commandStore,
            lockService,
            properties,
            CLOCK,
            org.mockito.Mockito.mock(
                com.ticketwar.reservationservice.seasonseat.SeasonSeatService.class));
  }

  @Test
  void getOwnedHold_shouldRestoreOriginalExpiryWithoutRenewingLock() {
    var hold = reservation(900L, 101L, 12000);
    when(commandStore.findById(900L)).thenReturn(Optional.of(hold));
    assertThat(service.getOwnedHold(hold.userId(), 900L).holdExpiresAt())
        .isEqualTo(hold.holdExpiresAt());
    org.mockito.Mockito.verifyNoInteractions(lockService);
  }

  @Test
  void getOwnedHold_shouldHideOtherUsersReservation() {
    when(commandStore.findById(900L)).thenReturn(Optional.of(reservation(900L, 101L, 12000)));
    assertThatThrownBy(() -> service.getOwnedHold(999L, 900L))
        .isInstanceOf(ResponseStatusException.class)
        .hasMessageContaining("404");
  }

  @Test
  void getOwnedHold_shouldDescribeOnlinePaperPickupAsPaper() {
    var hold = reservation(900L, 101L, 12000);
    when(commandStore.findById(900L))
        .thenReturn(
            Optional.of(
                new ReservationRecord(
                    hold.reservationId(),
                    hold.userId(),
                    hold.gameId(),
                    hold.seatId(),
                    hold.status(),
                    hold.seatStatus(),
                    hold.holdExpiresAt(),
                    null,
                    null,
                    null,
                    "ONLINE",
                    "GENERAL",
                    12000,
                    "ADULT",
                    "PAPER_PICKUP")));
    var response = service.getOwnedHold(hold.userId(), 900L);
    assertThat(response.deliveryMethodLabel()).isEqualTo("현장 종이 수령");
    assertThat(response.deliveryMethodGuide()).contains("온라인 예매", "종이 티켓");
    assertThat(response.deliveryMethodGuide()).doesNotContain("QR");
  }

  @Test
  void hold_shouldCreateReservationAfterAtomicLock() {
    SeatCatalogRecord seat = seat(101L, 12000);
    ReservationRecord reservation = reservation(900L, 101L, 12000);
    when(commandStore.findSeatCatalogForUpdate(7L, List.of(101L))).thenReturn(List.of(seat));
    when(commandStore.findActiveBySeatForUpdate(
            org.mockito.ArgumentMatchers.eq(101L), org.mockito.ArgumentMatchers.any()))
        .thenReturn(Optional.empty());
    when(commandStore.countActiveHoldsByUserId(
            org.mockito.ArgumentMatchers.eq(42L), org.mockito.ArgumentMatchers.any()))
        .thenReturn(0L);
    when(commandStore.insertHold(
            org.mockito.ArgumentMatchers.eq(42L),
            org.mockito.ArgumentMatchers.eq(7L),
            org.mockito.ArgumentMatchers.eq(101L),
            org.mockito.ArgumentMatchers.any(),
            org.mockito.ArgumentMatchers.eq(12000),
            org.mockito.ArgumentMatchers.eq("ADULT"),
            org.mockito.ArgumentMatchers.isNull(),
            org.mockito.ArgumentMatchers.eq("MOBILE_QR"),
            org.mockito.ArgumentMatchers.any()))
        .thenReturn(reservation);

    var response =
        service.hold(42L, new ReservationHoldRequestDto(7L, 101L, null, null, null, 12000), 7L);

    assertThat(response.reservationId()).isEqualTo(900L);
    assertThat(response.price()).isEqualTo(12000);
    verify(lockService).acquireOrThrow(List.of(101L), 42L, 480);
  }

  @Test
  void holdBatch_shouldRejectWhenAnotherUserAlreadyHoldsOneSeat() {
    when(commandStore.findSeatCatalogForUpdate(7L, List.of(101L, 102L)))
        .thenReturn(List.of(seat(101L, 12000), seat(102L, 12000)));
    when(commandStore.findActiveBySeatForUpdate(
            org.mockito.ArgumentMatchers.eq(101L), org.mockito.ArgumentMatchers.any()))
        .thenReturn(Optional.of(reservation(901L, 101L, 12000)));
    assertThatThrownBy(
            () ->
                service.holdBatch(
                    42L,
                    new ReservationHoldBatchRequestDto(
                        7L, List.of(101L, 102L), "ADULT", null, "MOBILE_QR", 12000),
                    7L))
        .isInstanceOf(ResponseStatusException.class)
        .hasMessageContaining("409 CONFLICT");

    verify(lockService, never())
        .acquireOrThrow(
            org.mockito.ArgumentMatchers.any(),
            org.mockito.ArgumentMatchers.any(),
            org.mockito.ArgumentMatchers.anyLong());
  }

  @Test
  void hold_shouldRejectWhenGatewayQueueGameDoesNotMatch() {
    assertThatThrownBy(
            () ->
                service.hold(
                    42L, new ReservationHoldRequestDto(7L, 101L, null, null, null, null), 8L))
        .isInstanceOf(ResponseStatusException.class)
        .hasMessageContaining("403 FORBIDDEN");
  }

  private SeatCatalogRecord seat(Long seatId, int price) {
    return new SeatCatalogRecord(seatId, 7L, SeatStatus.AVAILABLE, price, null, null);
  }

  private ReservationRecord reservation(Long reservationId, Long seatId, int price) {
    return new ReservationRecord(
        reservationId,
        99L,
        7L,
        seatId,
        ReservationStatus.HOLDING,
        "HELD",
        OffsetDateTime.now(CLOCK).plusMinutes(8),
        null,
        null,
        null,
        "ONLINE",
        "GENERAL",
        price,
        "ADULT",
        "MOBILE_QR");
  }
}

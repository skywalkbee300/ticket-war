package com.ticketwar.reservationservice.reservation.service;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ticketwar.reservationservice.reservation.config.ReservationExpiryProperties;
import com.ticketwar.reservationservice.reservation.dto.ReservationOperationRequestDto;
import com.ticketwar.reservationservice.reservation.repository.ReservationCommandStore;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

class ReservationHoldExpirySchedulerTest {

  @Test
  void expireExpiredHolds_shouldDelegateEachExpiredReservation() {
    ReservationCommandStore store = Mockito.mock(ReservationCommandStore.class);
    ReservationOperationService operationService = Mockito.mock(ReservationOperationService.class);
    ReservationExpiryProperties properties = new ReservationExpiryProperties();
    properties.setBatchSize(2);
    Clock clock = Clock.fixed(Instant.parse("2026-07-06T10:00:00Z"), ZoneOffset.UTC);
    when(store.findExpiredHoldIds(any(), eq(2))).thenReturn(List.of(10L, 11L));

    new ReservationHoldExpiryScheduler(store, operationService, properties, clock)
        .expireExpiredHolds();

    verify(operationService)
        .expire(
            eq(10L),
            eq(
                new ReservationOperationRequestDto(
                    null, "Reservation hold expired", "RESERVATION_EXPIRY_SCHEDULER")),
            eq("reservation-expiry"));
    verify(operationService)
        .expire(eq(11L), any(ReservationOperationRequestDto.class), eq("reservation-expiry"));
  }
}

package com.ticketwar.reservationservice.reservation.dto;

import java.util.List;

public record ReservationHoldBatchResponseDto(
    Long gameId, List<ReservationHoldResponseDto> holds) {}

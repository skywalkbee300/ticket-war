package com.ticketwar.reservationservice.reservation.dto;

import java.util.List;

public record PaymentEntryReservationBatchResponseDto(
    List<PaymentEntryReservationResponseDto> reservations) {}

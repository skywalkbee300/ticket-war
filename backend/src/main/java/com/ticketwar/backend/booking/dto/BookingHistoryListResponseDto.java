package com.ticketwar.backend.booking.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

public record BookingHistoryListResponseDto(
    @Schema(description = "내 예매 히스토리 목록") List<BookingHistoryItemResponseDto> bookings) {}

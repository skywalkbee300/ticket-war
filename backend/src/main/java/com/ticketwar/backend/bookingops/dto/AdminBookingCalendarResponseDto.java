package com.ticketwar.backend.bookingops.dto;

import java.util.List;

public record AdminBookingCalendarResponseDto(
    List<AdminBookingCalendarItemResponseDto> games) {}

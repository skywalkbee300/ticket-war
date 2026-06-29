package com.ticketwar.backend.pricing.dto;

import java.util.List;

public record AdminBookingAccessGrantListResponseDto(
    List<AdminBookingAccessGrantResponseDto> grants) {}

package com.ticketwar.backend.groupbooking.dto;

import java.util.List;

public record AdminGroupBookingRecommendationResponseDto(
    Long requestId,
    Integer requestedSeatCount,
    List<AdminGroupBookingRecommendationOptionDto> options) {}

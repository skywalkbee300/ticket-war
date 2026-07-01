package com.ticketwar.backend.groupbooking.dto;

import java.util.List;

public record AdminGroupBookingRecommendationOptionDto(
    String optionId,
    String summary,
    boolean split,
    Integer totalPrice,
    List<AdminGroupBookingSeatCandidateDto> seats) {}

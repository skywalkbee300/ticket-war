package com.ticketwar.backend.groupbooking.dto;

public record AdminGroupBookingSeatCandidateDto(
    Long seatId,
    String section,
    String rowLabel,
    Integer seatNumber,
    String grade,
    Integer price) {}

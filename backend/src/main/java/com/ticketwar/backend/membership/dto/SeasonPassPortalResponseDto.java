package com.ticketwar.backend.membership.dto;

import java.util.List;

public record SeasonPassPortalResponseDto(
    int totalTicketCount,
    int usedTicketCount,
    int unusedTicketCount,
    List<SeasonPassTicketResponseDto> tickets) {}

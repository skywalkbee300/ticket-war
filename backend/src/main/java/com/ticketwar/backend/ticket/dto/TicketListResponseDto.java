package com.ticketwar.backend.ticket.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

public record TicketListResponseDto(
    @Schema(description = "내 티켓 목록") List<TicketResponseDto> tickets) {}

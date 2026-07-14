package com.ticketwar.ticketservice.ticket.dto;

import java.util.List;

public record TicketProjectionQueryRequestDto(List<Long> reservationIds) {}

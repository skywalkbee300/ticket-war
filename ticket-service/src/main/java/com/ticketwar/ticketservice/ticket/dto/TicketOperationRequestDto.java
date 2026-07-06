package com.ticketwar.ticketservice.ticket.dto;

public record TicketOperationRequestDto(String eventId, String reason, Long actorId, String gate) {}

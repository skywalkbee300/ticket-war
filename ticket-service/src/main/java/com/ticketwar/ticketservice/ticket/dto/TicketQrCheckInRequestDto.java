package com.ticketwar.ticketservice.ticket.dto;

public record TicketQrCheckInRequestDto(String qrToken, Long actorId, String gate) {}

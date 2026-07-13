package com.ticketwar.backend.integration.ticketservice;

public record ExternalTicketVerifyRequest(String qrToken, Long actorId, String gate) {}

package com.ticketwar.backend.integration.ticketservice;

public record ExternalTicketOperationRequest(
    String eventId, String reason, Long actorId, String gate) {}

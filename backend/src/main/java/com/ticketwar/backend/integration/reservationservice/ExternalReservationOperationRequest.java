package com.ticketwar.backend.integration.reservationservice;

public record ExternalReservationOperationRequest(
    String eventId, String reason, String actorType) {}

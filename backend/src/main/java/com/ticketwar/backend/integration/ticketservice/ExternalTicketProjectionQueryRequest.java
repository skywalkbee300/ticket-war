package com.ticketwar.backend.integration.ticketservice;

import java.util.List;

public record ExternalTicketProjectionQueryRequest(List<Long> reservationIds) {}

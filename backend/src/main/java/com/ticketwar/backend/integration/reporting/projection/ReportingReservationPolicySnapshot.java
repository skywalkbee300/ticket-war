package com.ticketwar.backend.integration.reporting.projection;

public record ReportingReservationPolicySnapshot(
    long openMinutesBeforeGame, long closeMinutesBeforeGame) {}

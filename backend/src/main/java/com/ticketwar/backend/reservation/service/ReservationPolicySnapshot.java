package com.ticketwar.backend.reservation.service;

public record ReservationPolicySnapshot(
    int maxTicketsPerUserPerGame,
    long openMinutesBeforeGame,
    long closeMinutesBeforeGame,
    long cancellationDeadlineMinutesBeforeGame) {}

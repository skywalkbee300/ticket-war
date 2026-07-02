package com.ticketwar.backend.reporting.dto;

public record AdminOpsDashboardQueueDto(
    long activePermits, long waitingPermits, long availablePermits, int maxConcurrentPermits) {}

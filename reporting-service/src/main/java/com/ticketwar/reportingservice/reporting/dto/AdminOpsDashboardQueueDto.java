package com.ticketwar.reportingservice.reporting.dto;

public record AdminOpsDashboardQueueDto(
    long activePermits, long waitingPermits, long availablePermits, int maxConcurrentPermits) {}

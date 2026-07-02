package com.ticketwar.backend.reporting.dto;

public record AdminOpsDashboardFailureDto(
    long paymentFailureCount,
    double paymentFailureRate,
    long notificationFailureCount,
    long pendingInquiryCount) {}

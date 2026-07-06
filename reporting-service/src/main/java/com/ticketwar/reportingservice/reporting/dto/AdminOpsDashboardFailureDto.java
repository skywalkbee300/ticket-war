package com.ticketwar.reportingservice.reporting.dto;

public record AdminOpsDashboardFailureDto(
    long paymentFailureCount,
    double paymentFailureRate,
    long notificationFailureCount,
    long pendingInquiryCount) {}

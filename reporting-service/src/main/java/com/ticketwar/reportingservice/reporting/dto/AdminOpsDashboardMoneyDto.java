package com.ticketwar.reportingservice.reporting.dto;

public record AdminOpsDashboardMoneyDto(
    long grossRevenue, long refundAmount, long netRevenue, long successfulPaymentCount) {}

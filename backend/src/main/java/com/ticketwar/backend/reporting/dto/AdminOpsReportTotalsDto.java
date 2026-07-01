package com.ticketwar.backend.reporting.dto;

public record AdminOpsReportTotalsDto(
    long gameCount,
    long soldTicketCount,
    long cancelledTicketCount,
    long grossRevenue,
    long refundAmount,
    long netRevenue) {}

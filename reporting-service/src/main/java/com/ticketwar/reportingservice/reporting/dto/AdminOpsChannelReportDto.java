package com.ticketwar.reportingservice.reporting.dto;

import com.ticketwar.reportingservice.common.BookingChannel;

public record AdminOpsChannelReportDto(
    BookingChannel channel,
    long soldTicketCount,
    long cancelledTicketCount,
    long grossRevenue,
    long refundAmount,
    long netRevenue) {}

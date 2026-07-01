package com.ticketwar.backend.reporting.dto;

import com.ticketwar.backend.booking.entity.BookingChannel;

public record AdminOpsChannelReportDto(
    BookingChannel channel,
    long soldTicketCount,
    long cancelledTicketCount,
    long grossRevenue,
    long refundAmount,
    long netRevenue) {}

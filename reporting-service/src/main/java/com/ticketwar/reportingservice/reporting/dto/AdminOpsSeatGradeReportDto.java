package com.ticketwar.reportingservice.reporting.dto;

import com.ticketwar.reportingservice.common.SeatGrade;

public record AdminOpsSeatGradeReportDto(
    SeatGrade grade,
    long totalSeatCount,
    long soldSeatCount,
    double salesRate,
    long grossRevenue,
    long refundAmount,
    long netRevenue) {}

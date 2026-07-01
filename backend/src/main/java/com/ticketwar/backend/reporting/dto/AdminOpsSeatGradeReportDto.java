package com.ticketwar.backend.reporting.dto;

import com.ticketwar.backend.game.entity.SeatGrade;

public record AdminOpsSeatGradeReportDto(
    SeatGrade grade,
    long totalSeatCount,
    long soldSeatCount,
    double salesRate,
    long grossRevenue,
    long refundAmount,
    long netRevenue) {}

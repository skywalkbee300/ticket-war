package com.ticketwar.reportingservice.reporting.dto;

import com.ticketwar.reportingservice.common.GameStatus;
import java.time.OffsetDateTime;
import java.util.List;

public record AdminOpsGameReportDto(
    Long gameId,
    String homeTeam,
    String awayTeam,
    String stadiumName,
    OffsetDateTime startsAt,
    GameStatus status,
    long totalSeatCount,
    long soldTicketCount,
    long cancelledTicketCount,
    long grossRevenue,
    long refundAmount,
    long netRevenue,
    String settlementStatus,
    String settlementValidationStatus,
    java.time.OffsetDateTime settlementClosedAt,
    List<AdminOpsChannelReportDto> channelReports,
    List<AdminOpsSeatGradeReportDto> seatGradeReports) {}

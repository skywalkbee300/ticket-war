package com.ticketwar.reportingservice.reporting.projection;

import com.ticketwar.reportingservice.common.SeatGrade;

public record ReportingSeatSnapshot(Long gameId, SeatGrade grade) {}

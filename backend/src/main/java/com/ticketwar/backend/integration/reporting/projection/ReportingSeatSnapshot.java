package com.ticketwar.backend.integration.reporting.projection;

import com.ticketwar.backend.game.entity.SeatGrade;

public record ReportingSeatSnapshot(Long gameId, SeatGrade grade) {}

package com.ticketwar.reportingservice.reporting.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import java.time.OffsetDateTime;

public record ReportingSeatProjectionItemDto(
    @NotNull Long seatId,
    @NotNull Long gameId,
    @NotBlank @Pattern(regexp = "A|B|R|S|VIP") String seatGrade,
    @NotBlank
        @Pattern(
            regexp =
                "AVAILABLE|HELD|BOOKED|BLOCKED|RESERVED|SEASON_LOCKED|INVITATION_LOCKED|ADMIN_HELD|GROUP_LOCKED")
        String status,
    @NotNull OffsetDateTime updatedAt) {}

package com.ticketwar.backend.resale.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.OffsetDateTime;

public record ResaleOfferResponseDto(
    @Schema(description = "offer ID", example = "10") Long offerId,
    @Schema(description = "취소표 대기 ID", example = "1") Long waitlistEntryId,
    @Schema(description = "경기 ID", example = "1") Long gameId,
    @Schema(description = "좌석 ID", example = "101") Long seatId,
    @Schema(description = "offer 상태", example = "OFFERED") String status,
    @Schema(description = "offer 만료 시각") OffsetDateTime expiresAt) {}

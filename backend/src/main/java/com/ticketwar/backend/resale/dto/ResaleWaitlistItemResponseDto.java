package com.ticketwar.backend.resale.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.OffsetDateTime;

public record ResaleWaitlistItemResponseDto(
    @Schema(description = "취소표 대기 ID", example = "1") Long waitlistEntryId,
    @Schema(description = "경기 ID", example = "1") Long gameId,
    @Schema(description = "좌석 ID. 경기 단위 대기면 null", example = "101") Long seatId,
    @Schema(description = "대기 상태", example = "WAITING") String status,
    @Schema(description = "offer ID", example = "10") Long offerId,
    @Schema(description = "offer 상태", example = "OFFERED") String offerStatus,
    @Schema(description = "offer 만료 시각") OffsetDateTime offerExpiresAt) {}

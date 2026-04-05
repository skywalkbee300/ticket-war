package com.ticketwar.backend.reservation.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.OffsetDateTime;

public record AdminForceReleaseResponseDto(
    @Schema(description = "작업 수행 관리자 ID", example = "1") Long adminId,
    @Schema(description = "예약 ID", example = "1001") Long reservationId,
    @Schema(description = "경기 ID", example = "1") Long gameId,
    @Schema(description = "좌석 ID", example = "101") Long seatId,
    @Schema(description = "강제해제 후 예약 상태", example = "FAILED") String reservationStatus,
    @Schema(description = "강제해제 후 좌석 상태", example = "AVAILABLE") String seatStatus,
    @Schema(description = "운영자 입력 사유", example = "결제 실패로 인한 좌석 복구") String reason,
    @Schema(description = "실행 시각") OffsetDateTime executedAt) {}

package com.ticketwar.backend.reservation.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.OffsetDateTime;

public record AdminStadiumPolicyResponseDto(
    @Schema(description = "경기장 이름", example = "잠실 야구장") String stadiumName,
    @Schema(description = "경기당 1인 최대 예매 수", example = "2") int maxTicketsPerUserPerGame,
    @Schema(description = "경기 시작 몇 분 전부터 예매 오픈할지", example = "10080") long openMinutesBeforeGame,
    @Schema(description = "경기 시작 몇 분 전까지 예매 허용할지", example = "10") long closeMinutesBeforeGame,
    @Schema(description = "경기 시작 몇 분 전까지 취소 허용할지", example = "30")
        long cancellationDeadlineMinutesBeforeGame,
    @Schema(description = "정책 소스 (STADIUM_OVERRIDE 또는 DEFAULT)", example = "STADIUM_OVERRIDE")
        String policySource,
    @Schema(description = "마지막 업데이트 관리자 ID", example = "1") Long updatedBy,
    @Schema(description = "마지막 업데이트 시각", example = "2026-04-05T20:10:00+09:00")
        OffsetDateTime updatedAt) {}

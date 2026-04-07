package com.ticketwar.backend.traffic.dto;

import io.swagger.v3.oas.annotations.media.Schema;

public record QueueStatusResponseDto(
    @Schema(description = "대상 경기 ID", example = "1") Long gameId,
    @Schema(description = "현재 활성 토큰 수", example = "42") long activePermits,
    @Schema(description = "경기별 동시 진입 상한", example = "300") int maxConcurrentPermits,
    @Schema(description = "현재 즉시 진입 가능한 여유 슬롯 수", example = "258") long availablePermits,
    @Schema(description = "예상 대기 순번(즉시 진입 가능 시 0)", example = "0") long queuePosition,
    @Schema(description = "예상 대기 시간(초)", example = "0") long estimatedWaitSeconds,
    @Schema(description = "보호 API 호출 시 전달할 헤더 이름", example = "X-Queue-Token")
        String tokenHeaderName) {}

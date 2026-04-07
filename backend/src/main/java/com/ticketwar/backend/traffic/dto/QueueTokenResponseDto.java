package com.ticketwar.backend.traffic.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.OffsetDateTime;

public record QueueTokenResponseDto(
    @Schema(description = "대기열 토큰", example = "eyJhbGciOiJIUzI1NiJ9.eyJ1c2VySWQiOjF9...")
        String queueToken,
    @Schema(description = "대상 경기 ID", example = "1") Long gameId,
    @Schema(description = "만료 시각", example = "2026-04-05T12:00:30+09:00") OffsetDateTime expiresAt,
    @Schema(description = "현재 활성 토큰 수", example = "42") long activePermits,
    @Schema(description = "경기별 동시 진입 상한", example = "300") int maxConcurrentPermits,
    @Schema(description = "예상 대기 순번(즉시 진입 가능 시 0)", example = "0") long queuePosition,
    @Schema(description = "예상 대기 시간(초)", example = "0") long estimatedWaitSeconds,
    @Schema(description = "보호 API 호출 시 전달할 헤더 이름", example = "X-Queue-Token")
        String tokenHeaderName) {}

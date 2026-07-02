package com.ticketwar.backend.traffic.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

public record AdminTrafficBlockRuleRequestDto(
    @NotBlank @Schema(description = "차단 대상 유형(IP/USER)", example = "IP") String targetType,
    @NotBlank @Schema(description = "차단 대상 값", example = "203.0.113.10") String targetValue,
    @NotBlank @Schema(description = "차단 사유", example = "비정상 좌석 클릭 패턴") String reason,
    @Schema(description = "차단 지속 시간(초, 생략 시 수동 해제)", example = "300")
        Long expiresInSeconds) {}

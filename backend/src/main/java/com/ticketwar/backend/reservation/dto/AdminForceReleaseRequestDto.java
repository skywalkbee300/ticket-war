package com.ticketwar.backend.reservation.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record AdminForceReleaseRequestDto(
    @NotBlank @Size(max = 300) @Schema(description = "운영자 수동 해제 사유", example = "결제 실패로 인한 좌석 복구")
        String reason) {}

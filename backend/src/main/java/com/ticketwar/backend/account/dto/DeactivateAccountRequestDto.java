package com.ticketwar.backend.account.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Size;

public record DeactivateAccountRequestDto(
    @Schema(description = "탈퇴/비활성화 사유", example = "사용자 요청")
        @Size(max = 255, message = "사유는 255자 이하이어야 합니다.")
        String reason,
    @Schema(description = "개인정보 마스킹 여부", example = "true") boolean maskPersonalData) {}

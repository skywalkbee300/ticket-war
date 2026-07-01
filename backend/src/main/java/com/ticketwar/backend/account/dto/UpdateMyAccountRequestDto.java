package com.ticketwar.backend.account.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Size;

public record UpdateMyAccountRequestDto(
    @Schema(description = "표시 이름", example = "잠실 1루 팬")
        @Size(max = 80, message = "표시 이름은 80자 이하이어야 합니다.")
        String displayName,
    @Schema(description = "연락처", example = "010-1234-5678")
        @Size(max = 30, message = "연락처는 30자 이하이어야 합니다.")
        String phoneNumber) {}

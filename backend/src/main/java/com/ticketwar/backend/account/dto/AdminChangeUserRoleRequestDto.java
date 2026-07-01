package com.ticketwar.backend.account.dto;

import com.ticketwar.backend.global.security.Role;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record AdminChangeUserRoleRequestDto(
    @Schema(description = "변경할 권한", example = "OPS_ADMIN") @NotNull(message = "권한은 필수입니다.")
        Role role,
    @Schema(description = "변경 사유", example = "운영 담당자 지정")
        @Size(max = 255, message = "사유는 255자 이하이어야 합니다.")
        String reason) {}

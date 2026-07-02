package com.ticketwar.backend.account.dto;

import com.ticketwar.backend.global.validation.ValidEmail;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

public record PasswordResetRequestDto(
    @Schema(description = "비밀번호 재설정 대상 이메일", example = "fan@example.com")
        @NotBlank(message = "이메일은 필수입니다.")
        @ValidEmail
        String email) {}

package com.ticketwar.backend.account.dto;

import com.ticketwar.backend.global.validation.PasswordCharset;
import com.ticketwar.backend.global.validation.PasswordLength;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

public record ChangePasswordRequestDto(
    @Schema(description = "현재 비밀번호", example = "Passw0rd!") @NotBlank(message = "현재 비밀번호는 필수입니다.")
        String currentPassword,
    @Schema(description = "새 비밀번호", example = "NewPassw0rd!")
        @NotBlank(message = "새 비밀번호는 필수입니다.")
        @PasswordLength
        @PasswordCharset
        String newPassword) {}

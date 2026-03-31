package com.ticketwar.backend.auth.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

public record LoginRequestDto(
        @Schema(description = "로그인 이메일 주소", example = "user1@test.com")
        @NotBlank(message = "이메일은 필수입니다.")
        @Email(message = "이메일 형식이 올바르지 않습니다.")
        String email,

        @Schema(description = "로그인 비밀번호", example = "Passw0rd!")
        @NotBlank(message = "비밀번호는 필수입니다.")
        String password
) {
}

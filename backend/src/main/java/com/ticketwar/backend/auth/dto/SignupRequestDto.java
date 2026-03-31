package com.ticketwar.backend.auth.dto;

import com.ticketwar.backend.global.validation.PasswordCharset;
import com.ticketwar.backend.global.validation.PasswordLength;
import com.ticketwar.backend.global.validation.ValidEmail;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

public record SignupRequestDto(
        @Schema(description = "사용자 이메일 주소", example = "user1@test.com")
        @NotBlank(message = "이메일은 필수입니다.")
        @ValidEmail
        String email,

        @Schema(description = "로그인에 사용할 비밀번호", example = "Passw0rd!")
        @NotBlank(message = "비밀번호는 필수입니다.")
        @PasswordLength
        @PasswordCharset
        String password
) {
}

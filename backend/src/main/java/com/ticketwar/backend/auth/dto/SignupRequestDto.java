package com.ticketwar.backend.auth.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record SignupRequestDto(
        @Schema(description = "사용자 이메일 주소", example = "user1@test.com")
        @NotBlank(message = "이메일은 필수입니다.")
        @Email(message = "이메일 형식이 올바르지 않습니다.")
        String email,

        @Schema(description = "로그인에 사용할 비밀번호", example = "Passw0rd!")
        @NotBlank(message = "비밀번호는 필수입니다.")
        @Size(min = 4, max = 100, message = "비밀번호는 4자 이상 100자 이하이어야 합니다.")
        @Pattern(
                regexp = "^[\\x21-\\x7E]+$",
                message = "비밀번호는 영문, 숫자, 특수문자만 사용할 수 있습니다."
        )
        String password
) {
}

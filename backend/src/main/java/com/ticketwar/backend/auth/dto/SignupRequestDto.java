package com.ticketwar.backend.auth.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record SignupRequestDto(
        @NotBlank(message = "이메일은 필수입니다.")
        @Email(message = "이메일 형식이 올바르지 않습니다.")
        String email,

        @NotBlank(message = "비밀번호는 필수입니다.")
        @Size(min = 4, max = 100, message = "비밀번호는 4자 이상 100자 이하이어야 합니다.")
        @Pattern(
                regexp = "^[A-Za-z0-9!@#$%^&*()_+\\-=[\\]{};':\"\\\\|,.<>/?`~]+$",
                message = "비밀번호는 영문, 숫자, 특수문자만 사용할 수 있습니다."
        )
        String password
) {
}

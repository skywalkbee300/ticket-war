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
        String password,
    @Schema(description = "서비스 이용약관 동의 여부", example = "true") boolean termsAgreed,
    @Schema(description = "개인정보 처리방침 동의 여부", example = "true") boolean privacyPolicyAgreed,
    @Schema(description = "마케팅 정보 수신 동의 여부", example = "false") boolean marketingAgreed) {}

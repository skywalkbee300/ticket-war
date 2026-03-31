package com.ticketwar.backend.auth.dto;

import io.swagger.v3.oas.annotations.media.Schema;

public record SignupResponseDto(
        @Schema(description = "생성된 사용자 ID", example = "1")
        Long userId,
        @Schema(description = "가입한 이메일 주소", example = "user1@test.com")
        String email,
        @Schema(description = "할당된 권한", example = "USER")
        String role
) {
}

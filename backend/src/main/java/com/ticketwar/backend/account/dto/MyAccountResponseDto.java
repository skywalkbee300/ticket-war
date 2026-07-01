package com.ticketwar.backend.account.dto;

import com.ticketwar.backend.global.security.Role;
import com.ticketwar.backend.user.entity.User;
import com.ticketwar.backend.user.entity.UserStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;

public record MyAccountResponseDto(
    @Schema(description = "사용자 ID", example = "1") Long userId,
    @Schema(description = "이메일", example = "fan@example.com") String email,
    @Schema(description = "표시 이름", example = "잠실 1루 팬") String displayName,
    @Schema(description = "연락처", example = "010-1234-5678") String phoneNumber,
    @Schema(description = "권한", example = "USER") Role role,
    @Schema(description = "계정 상태", example = "ACTIVE") UserStatus status,
    @Schema(description = "비활성화 시각") OffsetDateTime deactivatedAt,
    @Schema(description = "가입 시각") LocalDateTime createdAt,
    @Schema(description = "수정 시각") LocalDateTime updatedAt) {

  public static MyAccountResponseDto from(User user) {
    return new MyAccountResponseDto(
        user.getId(),
        user.getEmail(),
        user.getDisplayName(),
        user.getPhoneNumber(),
        user.getRole(),
        user.getStatus(),
        user.getDeactivatedAt(),
        user.getCreatedAt(),
        user.getUpdatedAt());
  }
}

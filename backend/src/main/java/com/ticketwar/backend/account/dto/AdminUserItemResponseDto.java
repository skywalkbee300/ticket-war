package com.ticketwar.backend.account.dto;

import com.ticketwar.backend.global.security.Role;
import com.ticketwar.backend.user.entity.User;
import com.ticketwar.backend.user.entity.UserStatus;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;

public record AdminUserItemResponseDto(
    Long userId,
    String email,
    String displayName,
    String phoneNumberMasked,
    Role role,
    UserStatus status,
    OffsetDateTime deactivatedAt,
    LocalDateTime createdAt) {

  public static AdminUserItemResponseDto from(User user) {
    return new AdminUserItemResponseDto(
        user.getId(),
        user.getEmail(),
        user.getDisplayName(),
        maskPhone(user.getPhoneNumber()),
        user.getRole(),
        user.getStatus(),
        user.getDeactivatedAt(),
        user.getCreatedAt());
  }

  private static String maskPhone(String phoneNumber) {
    if (phoneNumber == null || phoneNumber.length() < 7) {
      return phoneNumber;
    }
    return phoneNumber.substring(0, 3) + "-****-" + phoneNumber.substring(phoneNumber.length() - 4);
  }
}

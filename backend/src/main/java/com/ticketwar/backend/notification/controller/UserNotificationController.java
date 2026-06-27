package com.ticketwar.backend.notification.controller;

import com.ticketwar.backend.notification.dto.UserNotificationListResponseDto;
import com.ticketwar.backend.notification.dto.UserNotificationReadAllResponseDto;
import com.ticketwar.backend.notification.dto.UserNotificationReadResponseDto;
import com.ticketwar.backend.notification.dto.UserNotificationUnreadCountResponseDto;
import com.ticketwar.backend.notification.service.UserNotificationService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/notifications")
public class UserNotificationController {

  private final UserNotificationService userNotificationService;

  public UserNotificationController(UserNotificationService userNotificationService) {
    this.userNotificationService = userNotificationService;
  }

  @GetMapping
  public ResponseEntity<UserNotificationListResponseDto> getMyNotifications(
      @AuthenticationPrincipal Long userId) {
    return ResponseEntity.ok(userNotificationService.getMyNotifications(userId));
  }

  @GetMapping("/unread-count")
  public ResponseEntity<UserNotificationUnreadCountResponseDto> getUnreadCount(
      @AuthenticationPrincipal Long userId) {
    return ResponseEntity.ok(userNotificationService.getUnreadCount(userId));
  }

  @PatchMapping("/read-all")
  public ResponseEntity<UserNotificationReadAllResponseDto> markAllRead(
      @AuthenticationPrincipal Long userId) {
    return ResponseEntity.ok(userNotificationService.markAllRead(userId));
  }

  @PatchMapping("/{notificationId}/read")
  public ResponseEntity<UserNotificationReadResponseDto> markRead(
      @AuthenticationPrincipal Long userId, @PathVariable Long notificationId) {
    return ResponseEntity.ok(userNotificationService.markRead(userId, notificationId));
  }
}

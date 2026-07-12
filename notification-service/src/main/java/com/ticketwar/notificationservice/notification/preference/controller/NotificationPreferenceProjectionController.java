package com.ticketwar.notificationservice.notification.preference.controller;

import com.ticketwar.notificationservice.notification.preference.dto.NotificationPreferenceProjectionRequest;
import com.ticketwar.notificationservice.notification.preference.service.NotificationPreferenceService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/internal/notifications/preferences")
public class NotificationPreferenceProjectionController {

  private final NotificationPreferenceService notificationPreferenceService;

  public NotificationPreferenceProjectionController(
      NotificationPreferenceService notificationPreferenceService) {
    this.notificationPreferenceService = notificationPreferenceService;
  }

  @PutMapping("/{userId}")
  public ResponseEntity<Void> sync(
      @PathVariable Long userId,
      @Valid @RequestBody NotificationPreferenceProjectionRequest request) {
    notificationPreferenceService.sync(userId, request);
    return ResponseEntity.noContent().build();
  }
}

package com.ticketwar.notificationservice.notification.preference.service;

import com.ticketwar.notificationservice.notification.entity.NotificationType;
import com.ticketwar.notificationservice.notification.preference.entity.NotificationPreference;
import com.ticketwar.notificationservice.notification.preference.repository.NotificationPreferenceRepository;
import java.time.Clock;
import java.time.OffsetDateTime;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class NotificationPreferenceService {

  private final NotificationPreferenceRepository notificationPreferenceRepository;
  private final Clock clock;

  public NotificationPreferenceService(
      NotificationPreferenceRepository notificationPreferenceRepository, Clock clock) {
    this.notificationPreferenceRepository = notificationPreferenceRepository;
    this.clock = clock;
  }

  public boolean allowsEmail(Long userId, NotificationType type) {
    if (userId == null) {
      return false;
    }
    return getOrDefault(userId).allowsEmail(type);
  }

  public boolean allowsSms(Long userId, NotificationType type) {
    if (userId == null) {
      return false;
    }
    return getOrDefault(userId).allowsSms(type);
  }

  public String getSmsPhoneNumber(Long userId) {
    if (userId == null) {
      return null;
    }
    return getOrDefault(userId).getPhoneNumber();
  }

  private NotificationPreference getOrDefault(Long userId) {
    return notificationPreferenceRepository
        .findById(userId)
        .orElseGet(() -> new NotificationPreference(userId, OffsetDateTime.now(clock)));
  }
}

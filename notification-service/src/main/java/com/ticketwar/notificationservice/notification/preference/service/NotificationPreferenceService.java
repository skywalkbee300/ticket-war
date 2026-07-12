package com.ticketwar.notificationservice.notification.preference.service;

import com.ticketwar.notificationservice.notification.entity.NotificationType;
import com.ticketwar.notificationservice.notification.preference.dto.NotificationPreferenceProjectionRequest;
import com.ticketwar.notificationservice.notification.preference.entity.NotificationPreference;
import com.ticketwar.notificationservice.notification.preference.repository.NotificationPreferenceRepository;
import java.time.Clock;
import java.time.OffsetDateTime;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class NotificationPreferenceService {

  private final NotificationPreferenceRepository notificationPreferenceRepository;
  private final Clock clock;

  public NotificationPreferenceService(
      NotificationPreferenceRepository notificationPreferenceRepository, Clock clock) {
    this.notificationPreferenceRepository = notificationPreferenceRepository;
    this.clock = clock;
  }

  @Transactional(readOnly = true)
  public boolean allowsEmail(Long userId, NotificationType type) {
    if (userId == null) {
      return false;
    }
    return getOrDefault(userId).allowsEmail(type);
  }

  @Transactional(readOnly = true)
  public boolean allowsSms(Long userId, NotificationType type) {
    if (userId == null) {
      return false;
    }
    return getOrDefault(userId).allowsSms(type);
  }

  @Transactional(readOnly = true)
  public String getSmsPhoneNumber(Long userId) {
    if (userId == null) {
      return null;
    }
    return getOrDefault(userId).getPhoneNumber();
  }

  public void sync(Long userId, NotificationPreferenceProjectionRequest request) {
    if (userId == null || request == null) {
      throw new IllegalArgumentException("Notification preference user and payload are required.");
    }
    notificationPreferenceRepository.upsertIfNewer(
        userId,
        request.emailEnabled(),
        request.smsEnabled(),
        normalize(request.phoneNumber()),
        request.paymentNotificationsEnabled(),
        request.refundNotificationsEnabled(),
        request.resaleOfferNotificationsEnabled(),
        request.gameChangeNotificationsEnabled(),
        request.inquiryNotificationsEnabled(),
        request.updatedAt());
  }

  private NotificationPreference getOrDefault(Long userId) {
    return notificationPreferenceRepository
        .findById(userId)
        .orElseGet(() -> new NotificationPreference(userId, OffsetDateTime.now(clock)));
  }

  private String normalize(String value) {
    return value == null || value.isBlank() ? null : value.trim();
  }
}

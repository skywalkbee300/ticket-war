package com.ticketwar.backend.notification.preference.service;

import com.ticketwar.backend.global.exception.BusinessException;
import com.ticketwar.backend.global.exception.CommonErrorCode;
import com.ticketwar.backend.integration.notificationservice.NotificationPreferenceProjectionSyncService;
import com.ticketwar.backend.notification.entity.NotificationType;
import com.ticketwar.backend.notification.preference.dto.NotificationPreferenceResponseDto;
import com.ticketwar.backend.notification.preference.dto.NotificationPreferenceUpdateRequestDto;
import com.ticketwar.backend.notification.preference.entity.NotificationPreference;
import com.ticketwar.backend.notification.preference.repository.NotificationPreferenceRepository;
import java.time.Clock;
import java.time.OffsetDateTime;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class NotificationPreferenceService {

  private final NotificationPreferenceRepository notificationPreferenceRepository;
  private final NotificationPreferenceProjectionSyncService projectionSyncService;
  private final Clock clock;

  public NotificationPreferenceService(
      NotificationPreferenceRepository notificationPreferenceRepository,
      NotificationPreferenceProjectionSyncService projectionSyncService,
      Clock clock) {
    this.notificationPreferenceRepository = notificationPreferenceRepository;
    this.projectionSyncService = projectionSyncService;
    this.clock = clock;
  }

  @Transactional(readOnly = true)
  public NotificationPreferenceResponseDto getMyPreference(Long userId) {
    validateUserId(userId);
    return toResponse(getOrDefault(userId));
  }

  public NotificationPreferenceResponseDto updateMyPreference(
      Long userId, NotificationPreferenceUpdateRequestDto request) {
    validateUserId(userId);
    NotificationPreference preference = getOrCreate(userId);
    preference.update(
        request.emailEnabled(),
        request.smsEnabled(),
        request.phoneNumber(),
        request.paymentNotificationsEnabled(),
        request.refundNotificationsEnabled(),
        request.resaleOfferNotificationsEnabled(),
        request.gameChangeNotificationsEnabled(),
        request.inquiryNotificationsEnabled(),
        now());
    projectionSyncService.sync(preference);
    return toResponse(preference);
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

  private NotificationPreference getOrCreate(Long userId) {
    return notificationPreferenceRepository
        .findById(userId)
        .orElseGet(
            () -> notificationPreferenceRepository.save(new NotificationPreference(userId, now())));
  }

  private NotificationPreference getOrDefault(Long userId) {
    return notificationPreferenceRepository
        .findById(userId)
        .orElseGet(() -> new NotificationPreference(userId, now()));
  }

  private NotificationPreferenceResponseDto toResponse(NotificationPreference preference) {
    return new NotificationPreferenceResponseDto(
        preference.isEmailEnabled(),
        preference.isSmsEnabled(),
        preference.getPhoneNumber(),
        preference.isPaymentNotificationsEnabled(),
        preference.isRefundNotificationsEnabled(),
        preference.isResaleOfferNotificationsEnabled(),
        preference.isGameChangeNotificationsEnabled(),
        preference.isInquiryNotificationsEnabled());
  }

  private void validateUserId(Long userId) {
    if (userId == null) {
      throw new BusinessException(CommonErrorCode.UNAUTHORIZED);
    }
  }

  private OffsetDateTime now() {
    return OffsetDateTime.now(clock);
  }
}

package com.ticketwar.backend.integration.notificationservice;

import com.ticketwar.backend.global.exception.BusinessException;
import com.ticketwar.backend.global.exception.CommonErrorCode;
import com.ticketwar.backend.notification.preference.entity.NotificationPreference;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClientException;

@Service
public class NotificationPreferenceProjectionSyncService {

  private final ExternalNotificationServiceProperties properties;
  private final ExternalNotificationServiceClient client;

  public NotificationPreferenceProjectionSyncService(
      ExternalNotificationServiceProperties properties, ExternalNotificationServiceClient client) {
    this.properties = properties;
    this.client = client;
  }

  public void sync(NotificationPreference preference) {
    if (!properties.isPreferenceSyncEnabled()) {
      return;
    }
    try {
      client.syncPreference(
          preference.getUserId(),
          new ExternalNotificationPreferenceSyncRequest(
              preference.isEmailEnabled(),
              preference.isSmsEnabled(),
              preference.getPhoneNumber(),
              preference.isPaymentNotificationsEnabled(),
              preference.isRefundNotificationsEnabled(),
              preference.isResaleOfferNotificationsEnabled(),
              preference.isGameChangeNotificationsEnabled(),
              preference.isInquiryNotificationsEnabled(),
              preference.getUpdatedAt()));
    } catch (RestClientException exception) {
      throw new BusinessException(
          CommonErrorCode.UPSTREAM_SERVICE_UNAVAILABLE,
          "notification-service preference synchronization failed: " + exception.getMessage());
    }
  }
}

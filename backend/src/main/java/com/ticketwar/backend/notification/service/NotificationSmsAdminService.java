package com.ticketwar.backend.notification.service;

import com.ticketwar.backend.notification.dto.AdminNotificationSmsFailureItemResponseDto;
import com.ticketwar.backend.notification.dto.AdminNotificationSmsFailureListResponseDto;
import com.ticketwar.backend.notification.dto.AdminNotificationSmsRetryResponseDto;
import com.ticketwar.backend.notification.entity.NotificationSmsStatus;
import com.ticketwar.backend.notification.entity.UserNotification;
import com.ticketwar.backend.notification.repository.UserNotificationRepository;
import java.util.List;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class NotificationSmsAdminService {

  private static final List<NotificationSmsStatus> FAILURE_STATUSES =
      List.of(
          NotificationSmsStatus.FAILED,
          NotificationSmsStatus.RETRYING,
          NotificationSmsStatus.PERMANENTLY_FAILED);

  private final UserNotificationRepository userNotificationRepository;
  private final NotificationSmsDeliveryService notificationSmsDeliveryService;

  public NotificationSmsAdminService(
      UserNotificationRepository userNotificationRepository,
      NotificationSmsDeliveryService notificationSmsDeliveryService) {
    this.userNotificationRepository = userNotificationRepository;
    this.notificationSmsDeliveryService = notificationSmsDeliveryService;
  }

  @Transactional(readOnly = true)
  public AdminNotificationSmsFailureListResponseDto getSmsFailures(int size) {
    int normalizedSize = Math.min(Math.max(1, size), 100);
    return new AdminNotificationSmsFailureListResponseDto(
        userNotificationRepository
            .findBySmsStatuses(FAILURE_STATUSES, PageRequest.of(0, normalizedSize))
            .stream()
            .map(this::toFailureItem)
            .toList());
  }

  public AdminNotificationSmsRetryResponseDto retry(Long notificationId) {
    return new AdminNotificationSmsRetryResponseDto(
        notificationSmsDeliveryService.requestManualRetry(notificationId));
  }

  private AdminNotificationSmsFailureItemResponseDto toFailureItem(UserNotification notification) {
    return new AdminNotificationSmsFailureItemResponseDto(
        notification.getId(),
        notification.getUserId(),
        notification.getType().name(),
        notification.getTitle(),
        notification.getTargetType(),
        notification.getTargetId(),
        notification.getSmsStatus().name(),
        notification.getSmsRetryCount(),
        notification.getSmsNextAttemptAt(),
        notification.getSmsLastAttemptAt(),
        notification.getSmsFailureMessage(),
        notification.getCreatedAt());
  }
}

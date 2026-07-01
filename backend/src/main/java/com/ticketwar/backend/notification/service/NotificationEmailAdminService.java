package com.ticketwar.backend.notification.service;

import com.ticketwar.backend.notification.dto.AdminNotificationEmailFailureItemResponseDto;
import com.ticketwar.backend.notification.dto.AdminNotificationEmailFailureListResponseDto;
import com.ticketwar.backend.notification.dto.AdminNotificationEmailRetryResponseDto;
import com.ticketwar.backend.notification.entity.NotificationEmailStatus;
import com.ticketwar.backend.notification.entity.UserNotification;
import com.ticketwar.backend.notification.repository.UserNotificationRepository;
import java.util.List;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class NotificationEmailAdminService {

  private static final List<NotificationEmailStatus> FAILURE_STATUSES =
      List.of(
          NotificationEmailStatus.FAILED,
          NotificationEmailStatus.RETRYING,
          NotificationEmailStatus.PERMANENTLY_FAILED);

  private final UserNotificationRepository userNotificationRepository;
  private final NotificationEmailDeliveryService notificationEmailDeliveryService;

  public NotificationEmailAdminService(
      UserNotificationRepository userNotificationRepository,
      NotificationEmailDeliveryService notificationEmailDeliveryService) {
    this.userNotificationRepository = userNotificationRepository;
    this.notificationEmailDeliveryService = notificationEmailDeliveryService;
  }

  @Transactional(readOnly = true)
  public AdminNotificationEmailFailureListResponseDto getEmailFailures(int size) {
    int normalizedSize = Math.min(Math.max(1, size), 100);
    return new AdminNotificationEmailFailureListResponseDto(
        userNotificationRepository
            .findByEmailStatuses(FAILURE_STATUSES, PageRequest.of(0, normalizedSize))
            .stream()
            .map(this::toFailureItem)
            .toList());
  }

  public AdminNotificationEmailRetryResponseDto retry(Long notificationId) {
    return new AdminNotificationEmailRetryResponseDto(
        notificationEmailDeliveryService.requestManualRetry(notificationId));
  }

  private AdminNotificationEmailFailureItemResponseDto toFailureItem(
      UserNotification notification) {
    return new AdminNotificationEmailFailureItemResponseDto(
        notification.getId(),
        notification.getUserId(),
        notification.getType().name(),
        notification.getTitle(),
        notification.getTargetType(),
        notification.getTargetId(),
        notification.getEmailStatus().name(),
        notification.getEmailRetryCount(),
        notification.getEmailNextAttemptAt(),
        notification.getEmailLastAttemptAt(),
        notification.getEmailFailureMessage(),
        notification.getCreatedAt());
  }
}

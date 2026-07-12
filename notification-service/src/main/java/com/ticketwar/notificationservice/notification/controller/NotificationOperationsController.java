package com.ticketwar.notificationservice.notification.controller;

import com.ticketwar.notificationservice.notification.entity.NotificationEmailStatus;
import com.ticketwar.notificationservice.notification.entity.NotificationSmsStatus;
import com.ticketwar.notificationservice.notification.entity.UserNotification;
import com.ticketwar.notificationservice.notification.repository.UserNotificationRepository;
import com.ticketwar.notificationservice.notification.service.NotificationEmailDeliveryService;
import com.ticketwar.notificationservice.notification.service.NotificationSmsDeliveryService;
import java.time.OffsetDateTime;
import java.util.List;
import org.springframework.data.domain.PageRequest;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/internal/notifications")
public class NotificationOperationsController {

  private static final List<NotificationEmailStatus> EMAIL_FAILURE_STATUSES =
      List.of(NotificationEmailStatus.FAILED, NotificationEmailStatus.PERMANENTLY_FAILED);
  private static final List<NotificationSmsStatus> SMS_FAILURE_STATUSES =
      List.of(NotificationSmsStatus.FAILED, NotificationSmsStatus.PERMANENTLY_FAILED);

  private final UserNotificationRepository userNotificationRepository;
  private final NotificationEmailDeliveryService notificationEmailDeliveryService;
  private final NotificationSmsDeliveryService notificationSmsDeliveryService;

  public NotificationOperationsController(
      UserNotificationRepository userNotificationRepository,
      NotificationEmailDeliveryService notificationEmailDeliveryService,
      NotificationSmsDeliveryService notificationSmsDeliveryService) {
    this.userNotificationRepository = userNotificationRepository;
    this.notificationEmailDeliveryService = notificationEmailDeliveryService;
    this.notificationSmsDeliveryService = notificationSmsDeliveryService;
  }

  @GetMapping("/email/failures")
  public NotificationFailureListResponse emailFailures(
      @RequestParam(name = "limit", defaultValue = "50") int limit) {
    return new NotificationFailureListResponse(
        userNotificationRepository
            .findByEmailStatuses(EMAIL_FAILURE_STATUSES, PageRequest.of(0, normalizeLimit(limit)))
            .stream()
            .map(NotificationFailureItemResponse::fromEmail)
            .toList());
  }

  @PostMapping("/email/failures/{notificationId}/retry")
  public NotificationRetryResponse retryEmail(@PathVariable Long notificationId) {
    return new NotificationRetryResponse(
        notificationId,
        "email",
        notificationEmailDeliveryService.requestManualRetry(notificationId));
  }

  @GetMapping("/sms/failures")
  public NotificationFailureListResponse smsFailures(
      @RequestParam(name = "limit", defaultValue = "50") int limit) {
    return new NotificationFailureListResponse(
        userNotificationRepository
            .findBySmsStatuses(SMS_FAILURE_STATUSES, PageRequest.of(0, normalizeLimit(limit)))
            .stream()
            .map(NotificationFailureItemResponse::fromSms)
            .toList());
  }

  @GetMapping("/summary")
  public NotificationOperationalSummaryResponse operationalSummary() {
    return new NotificationOperationalSummaryResponse(
        userNotificationRepository.countDeliveryFailures(
            EMAIL_FAILURE_STATUSES, SMS_FAILURE_STATUSES));
  }

  @PostMapping("/sms/failures/{notificationId}/retry")
  public NotificationRetryResponse retrySms(@PathVariable Long notificationId) {
    return new NotificationRetryResponse(
        notificationId, "sms", notificationSmsDeliveryService.requestManualRetry(notificationId));
  }

  private int normalizeLimit(int limit) {
    if (limit < 1) {
      return 1;
    }
    return Math.min(limit, 200);
  }

  public record NotificationFailureListResponse(List<NotificationFailureItemResponse> items) {}

  public record NotificationFailureItemResponse(
      Long notificationId,
      Long userId,
      String channel,
      String status,
      Integer retryCount,
      OffsetDateTime nextAttemptAt,
      OffsetDateTime lastAttemptAt,
      String failureMessage,
      String title,
      String targetType,
      String targetId,
      OffsetDateTime createdAt) {

    static NotificationFailureItemResponse fromEmail(UserNotification notification) {
      return new NotificationFailureItemResponse(
          notification.getId(),
          notification.getUserId(),
          "email",
          notification.getEmailStatus().name(),
          notification.getEmailRetryCount(),
          notification.getEmailNextAttemptAt(),
          notification.getEmailLastAttemptAt(),
          notification.getEmailFailureMessage(),
          notification.getTitle(),
          notification.getTargetType(),
          notification.getTargetId(),
          notification.getCreatedAt());
    }

    static NotificationFailureItemResponse fromSms(UserNotification notification) {
      return new NotificationFailureItemResponse(
          notification.getId(),
          notification.getUserId(),
          "sms",
          notification.getSmsStatus().name(),
          notification.getSmsRetryCount(),
          notification.getSmsNextAttemptAt(),
          notification.getSmsLastAttemptAt(),
          notification.getSmsFailureMessage(),
          notification.getTitle(),
          notification.getTargetType(),
          notification.getTargetId(),
          notification.getCreatedAt());
    }
  }

  public record NotificationRetryResponse(Long notificationId, String channel, boolean accepted) {}

  public record NotificationOperationalSummaryResponse(long failureCount) {}
}

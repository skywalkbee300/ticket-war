package com.ticketwar.notificationservice.msa.kafka;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ticketwar.notificationservice.notification.entity.NotificationType;
import com.ticketwar.notificationservice.notification.outbox.dto.NotificationRequestPayload;
import com.ticketwar.notificationservice.notification.service.UserNotificationService;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Service;

@Service
public class KafkaNotificationEventConsumer {

  private static final String CONSUMER_NAME = "notification-service";
  private static final String INVALID_EVENT_TYPE = "invalid.kafka.message.v1";
  private static final Logger log = LoggerFactory.getLogger(KafkaNotificationEventConsumer.class);

  private final ObjectMapper objectMapper;
  private final KafkaConsumerInboxStore inboxStore;
  private final KafkaFailedEventStore failedEventStore;
  private final KafkaEventMetrics metrics;
  private final UserNotificationService userNotificationService;

  public KafkaNotificationEventConsumer(
      ObjectMapper objectMapper,
      KafkaConsumerInboxStore inboxStore,
      KafkaFailedEventStore failedEventStore,
      KafkaEventMetrics metrics,
      UserNotificationService userNotificationService) {
    this.objectMapper = objectMapper;
    this.inboxStore = inboxStore;
    this.failedEventStore = failedEventStore;
    this.metrics = metrics;
    this.userNotificationService = userNotificationService;
  }

  @KafkaListener(
      topics = "#{'${app.msa.kafka.consumer.topics:}'.split(',')}",
      groupId = "${app.msa.kafka.consumer.group-id:notification-service}",
      autoStartup = "${app.msa.kafka.consumer.enabled:false}")
  public boolean consume(String message) throws Exception {
    KafkaDomainEventEnvelope event = parse(message);
    if (!inboxStore.start(event, CONSUMER_NAME)) {
      metrics.recordConsumerDuplicate(CONSUMER_NAME, event.eventType());
      boolean processed = inboxStore.isProcessed(event.eventId(), CONSUMER_NAME);
      if (processed) {
        failedEventStore.resolveByEventId(event.eventId());
      }
      return processed;
    }

    try {
      toNotificationPayload(event).ifPresent(userNotificationService::createRequestedNotification);
      inboxStore.markProcessed(event, CONSUMER_NAME);
      failedEventStore.resolveByEventId(event.eventId());
      metrics.recordConsumerProcessed(CONSUMER_NAME, event.eventType());
      return true;
    } catch (Exception exception) {
      inboxStore.markFailed(event, CONSUMER_NAME, exception.getMessage());
      boolean firstFailure = failedEventStore.recordFailure(event, message, exception.getMessage());
      metrics.recordConsumerFailed(CONSUMER_NAME, event.eventType());
      if (firstFailure) {
        metrics.recordConsumerFailedEvent(CONSUMER_NAME, event.eventType());
      }
      throw exception;
    }
  }

  private KafkaDomainEventEnvelope parse(String message) throws Exception {
    try {
      KafkaDomainEventEnvelope event =
          objectMapper.readValue(message, KafkaDomainEventEnvelope.class);
      validate(event);
      return event;
    } catch (Exception exception) {
      boolean firstFailure =
          failedEventStore.recordUnparseableFailure(message, exception.getMessage());
      metrics.recordConsumerFailed(CONSUMER_NAME, INVALID_EVENT_TYPE);
      if (firstFailure) {
        metrics.recordConsumerFailedEvent(CONSUMER_NAME, INVALID_EVENT_TYPE);
      }
      throw exception;
    }
  }

  private Optional<NotificationRequestPayload> toNotificationPayload(
      KafkaDomainEventEnvelope event) {
    if ("notification.send.requested.v1".equals(event.eventType())) {
      return Optional.ofNullable(
          objectMapper.convertValue(event.payload(), NotificationRequestPayload.class));
    }

    NotificationType type = notificationType(event.eventType());
    Long userId = userId(event.payload());
    if (type == null || userId == null) {
      log.debug(
          "Skip Kafka notification projection: eventId={}, eventType={}",
          event.eventId(),
          event.eventType());
      return Optional.empty();
    }

    return Optional.of(
        new NotificationRequestPayload(
            userId,
            type,
            title(type),
            body(type),
            event.aggregateType(),
            targetId(event),
            "notification:kafka:" + event.eventId() + ":" + event.eventType()));
  }

  private NotificationType notificationType(String eventType) {
    return switch (eventType) {
      case "payment.succeeded.v1" -> NotificationType.PAYMENT_SUCCESS;
      case "payment.failed.v1" -> NotificationType.PAYMENT_FAILED;
      case "payment.refund.completed.v1" -> NotificationType.REFUND_COMPLETED;
      case "reservation.cancelled.v1", "reservation.expired.v1", "reservation.failed.v1" ->
          NotificationType.PAYMENT_CANCELLED;
      case "ticket.issued.v1" -> NotificationType.TICKET_ISSUED;
      case "ticket.cancelled.v1" -> NotificationType.PAYMENT_CANCELLED;
      case "ticket.gift.requested.v1" -> NotificationType.TICKET_GIFT_REQUESTED;
      case "ticket.gift.accepted.v1" -> NotificationType.TICKET_GIFT_ACCEPTED;
      case "ticket.gift.declined.v1" -> NotificationType.TICKET_GIFT_DECLINED;
      case "ticket.gift.revoked.v1" -> NotificationType.TICKET_GIFT_REVOKED;
      case "ticket.gift.expired.v1" -> NotificationType.TICKET_GIFT_EXPIRED;
      case "resale.offer.issued.v1" -> NotificationType.RESALE_OFFERED;
      case "game.changed.v1" -> NotificationType.GAME_POSTPONED;
      default -> null;
    };
  }

  private String title(NotificationType type) {
    return switch (type) {
      case PAYMENT_SUCCESS -> "결제가 완료되었습니다";
      case PAYMENT_FAILED -> "결제가 실패했습니다";
      case PAYMENT_CANCELLED -> "예매 상태가 변경되었습니다";
      case REFUND_COMPLETED -> "환불이 완료되었습니다";
      case TICKET_ISSUED -> "티켓이 발급되었습니다";
      case TICKET_GIFT_REQUESTED -> "티켓 선물이 도착했습니다";
      case TICKET_GIFT_ACCEPTED -> "티켓 선물이 수락되었습니다";
      case TICKET_GIFT_DECLINED -> "티켓 선물이 거절되었습니다";
      case TICKET_GIFT_REVOKED -> "티켓 선물이 회수되었습니다";
      case TICKET_GIFT_EXPIRED -> "티켓 선물 요청이 만료되었습니다";
      case RESALE_OFFERED -> "취소표 제안이 도착했습니다";
      case GAME_POSTPONED -> "경기 일정이 변경되었습니다";
      default -> "예매 알림";
    };
  }

  private String body(NotificationType type) {
    return switch (type) {
      case PAYMENT_SUCCESS -> "결제와 예매가 정상적으로 반영되었습니다. 내 티켓에서 확인해 주세요.";
      case PAYMENT_FAILED -> "결제가 완료되지 않았습니다. 좌석 선택 또는 결제 상태를 다시 확인해 주세요.";
      case PAYMENT_CANCELLED -> "예매 또는 티켓 상태가 변경되었습니다. 마이 예매에서 상세 상태를 확인해 주세요.";
      case REFUND_COMPLETED -> "환불 처리가 완료되었습니다. 거래내역에서 상세 정보를 확인할 수 있습니다.";
      case TICKET_ISSUED -> "입장 가능한 티켓이 발급되었습니다. 경기장 입장 전 티켓 상태를 확인해 주세요.";
      case TICKET_GIFT_REQUESTED -> "선물 받은 티켓을 확인하고 제한 시간 안에 수락 또는 거절해 주세요.";
      case TICKET_GIFT_ACCEPTED -> "보낸 티켓 선물이 수락되었습니다.";
      case TICKET_GIFT_DECLINED -> "보낸 티켓 선물이 거절되었습니다.";
      case TICKET_GIFT_REVOKED -> "티켓 선물 요청이 보낸 사용자에 의해 회수되었습니다.";
      case TICKET_GIFT_EXPIRED -> "티켓 선물 요청이 만료되어 원래 소유자에게 유지됩니다.";
      case RESALE_OFFERED -> "대기 중이던 취소표 제안이 도착했습니다. 제한 시간 안에 확인해 주세요.";
      case GAME_POSTPONED -> "경기 일정 또는 상태가 변경되었습니다. 공지와 예매 상태를 확인해 주세요.";
      default -> "예매 관련 상태가 변경되었습니다.";
    };
  }

  private Long userId(JsonNode payload) {
    if (payload == null || payload.isNull()) {
      return null;
    }
    for (String field : new String[] {"userId", "ownerUserId", "recipientUserId"}) {
      JsonNode node = payload.get(field);
      if (node != null && node.canConvertToLong()) {
        return node.asLong();
      }
    }
    return null;
  }

  private String targetId(KafkaDomainEventEnvelope event) {
    if (event.aggregateId() != null && !event.aggregateId().isBlank()) {
      return event.aggregateId();
    }
    return event.eventId();
  }

  private void validate(KafkaDomainEventEnvelope event) {
    if (event == null || event.eventId() == null || event.eventId().isBlank()) {
      throw new IllegalArgumentException("Kafka domain event must contain eventId.");
    }
    if (event.eventType() == null || event.eventType().isBlank()) {
      throw new IllegalArgumentException("Kafka domain event must contain eventType.");
    }
  }
}

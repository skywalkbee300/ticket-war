package com.ticketwar.notificationservice.notification.preference.entity;

import com.ticketwar.notificationservice.notification.entity.NotificationType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.OffsetDateTime;

@Entity
@Table(name = "notification_preferences")
public class NotificationPreference {

  @Id private Long userId;

  @Column(nullable = false)
  private boolean emailEnabled;

  @Column(nullable = false)
  private boolean smsEnabled;

  @Column(length = 30)
  private String phoneNumber;

  @Column(nullable = false)
  private boolean paymentNotificationsEnabled;

  @Column(nullable = false)
  private boolean refundNotificationsEnabled;

  @Column(nullable = false)
  private boolean resaleOfferNotificationsEnabled;

  @Column(nullable = false)
  private boolean gameChangeNotificationsEnabled;

  @Column(nullable = false)
  private boolean inquiryNotificationsEnabled;

  @Column(nullable = false)
  private OffsetDateTime createdAt;

  @Column(nullable = false)
  private OffsetDateTime updatedAt;

  protected NotificationPreference() {}

  public NotificationPreference(Long userId, OffsetDateTime now) {
    this.userId = userId;
    this.emailEnabled = true;
    this.smsEnabled = false;
    this.paymentNotificationsEnabled = true;
    this.refundNotificationsEnabled = true;
    this.resaleOfferNotificationsEnabled = true;
    this.gameChangeNotificationsEnabled = true;
    this.inquiryNotificationsEnabled = true;
    this.createdAt = now;
    this.updatedAt = now;
  }

  public boolean allowsEmail(NotificationType type) {
    return emailEnabled && allowsType(type);
  }

  public boolean allowsSms(NotificationType type) {
    return smsEnabled && allowsType(type) && phoneNumber != null && !phoneNumber.isBlank();
  }

  public String getPhoneNumber() {
    return phoneNumber;
  }

  private boolean allowsType(NotificationType type) {
    return switch (type) {
      case PAYMENT_SUCCESS, PAYMENT_FAILED, TICKET_ISSUED -> paymentNotificationsEnabled;
      case PAYMENT_CANCELLED, REFUND_COMPLETED -> refundNotificationsEnabled;
      case RESALE_OFFERED, RESALE_OFFER_ACCEPTED, RESALE_OFFER_DECLINED, RESALE_OFFER_EXPIRED ->
          resaleOfferNotificationsEnabled;
      case GAME_CANCELED, GAME_POSTPONED -> gameChangeNotificationsEnabled;
      case INQUIRY_ANSWERED -> inquiryNotificationsEnabled;
      default -> true;
    };
  }
}

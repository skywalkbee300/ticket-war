package com.ticketwar.backend.notification.preference.entity;

import com.ticketwar.backend.notification.entity.NotificationType;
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

  public Long getUserId() {
    return userId;
  }

  public boolean isEmailEnabled() {
    return emailEnabled;
  }

  public boolean isSmsEnabled() {
    return smsEnabled;
  }

  public String getPhoneNumber() {
    return phoneNumber;
  }

  public boolean isPaymentNotificationsEnabled() {
    return paymentNotificationsEnabled;
  }

  public boolean isRefundNotificationsEnabled() {
    return refundNotificationsEnabled;
  }

  public boolean isResaleOfferNotificationsEnabled() {
    return resaleOfferNotificationsEnabled;
  }

  public boolean isGameChangeNotificationsEnabled() {
    return gameChangeNotificationsEnabled;
  }

  public boolean isInquiryNotificationsEnabled() {
    return inquiryNotificationsEnabled;
  }

  public OffsetDateTime getCreatedAt() {
    return createdAt;
  }

  public OffsetDateTime getUpdatedAt() {
    return updatedAt;
  }

  public boolean allowsEmail(NotificationType type) {
    return emailEnabled && allowsType(type);
  }

  public boolean allowsSms(NotificationType type) {
    return smsEnabled && allowsType(type) && phoneNumber != null && !phoneNumber.isBlank();
  }

  public void update(
      boolean emailEnabled,
      boolean smsEnabled,
      String phoneNumber,
      boolean paymentNotificationsEnabled,
      boolean refundNotificationsEnabled,
      boolean resaleOfferNotificationsEnabled,
      boolean gameChangeNotificationsEnabled,
      boolean inquiryNotificationsEnabled,
      OffsetDateTime updatedAt) {
    this.emailEnabled = emailEnabled;
    this.smsEnabled = smsEnabled;
    this.phoneNumber = normalizePhoneNumber(phoneNumber);
    this.paymentNotificationsEnabled = paymentNotificationsEnabled;
    this.refundNotificationsEnabled = refundNotificationsEnabled;
    this.resaleOfferNotificationsEnabled = resaleOfferNotificationsEnabled;
    this.gameChangeNotificationsEnabled = gameChangeNotificationsEnabled;
    this.inquiryNotificationsEnabled = inquiryNotificationsEnabled;
    this.updatedAt = updatedAt;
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

  private String normalizePhoneNumber(String value) {
    if (value == null || value.isBlank()) {
      return null;
    }
    return value.trim();
  }
}

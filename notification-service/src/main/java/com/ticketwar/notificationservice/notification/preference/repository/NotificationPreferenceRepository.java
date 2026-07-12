package com.ticketwar.notificationservice.notification.preference.repository;

import com.ticketwar.notificationservice.notification.preference.entity.NotificationPreference;
import java.time.OffsetDateTime;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface NotificationPreferenceRepository
    extends JpaRepository<NotificationPreference, Long> {

  @Modifying
  @Query(
      value =
          """
          INSERT INTO notification_preferences (
            user_id, email_enabled, sms_enabled, phone_number,
            payment_notifications_enabled, refund_notifications_enabled,
            resale_offer_notifications_enabled, game_change_notifications_enabled,
            inquiry_notifications_enabled, created_at, updated_at
          )
          VALUES (
            :userId, :emailEnabled, :smsEnabled, :phoneNumber,
            :paymentEnabled, :refundEnabled, :resaleEnabled, :gameChangeEnabled,
            :inquiryEnabled, :updatedAt, :updatedAt
          )
          ON CONFLICT (user_id) DO UPDATE SET
            email_enabled = EXCLUDED.email_enabled,
            sms_enabled = EXCLUDED.sms_enabled,
            phone_number = EXCLUDED.phone_number,
            payment_notifications_enabled = EXCLUDED.payment_notifications_enabled,
            refund_notifications_enabled = EXCLUDED.refund_notifications_enabled,
            resale_offer_notifications_enabled = EXCLUDED.resale_offer_notifications_enabled,
            game_change_notifications_enabled = EXCLUDED.game_change_notifications_enabled,
            inquiry_notifications_enabled = EXCLUDED.inquiry_notifications_enabled,
            updated_at = EXCLUDED.updated_at
          WHERE notification_preferences.updated_at <= EXCLUDED.updated_at
          """,
      nativeQuery = true)
  int upsertIfNewer(
      @Param("userId") Long userId,
      @Param("emailEnabled") boolean emailEnabled,
      @Param("smsEnabled") boolean smsEnabled,
      @Param("phoneNumber") String phoneNumber,
      @Param("paymentEnabled") boolean paymentEnabled,
      @Param("refundEnabled") boolean refundEnabled,
      @Param("resaleEnabled") boolean resaleEnabled,
      @Param("gameChangeEnabled") boolean gameChangeEnabled,
      @Param("inquiryEnabled") boolean inquiryEnabled,
      @Param("updatedAt") OffsetDateTime updatedAt);
}

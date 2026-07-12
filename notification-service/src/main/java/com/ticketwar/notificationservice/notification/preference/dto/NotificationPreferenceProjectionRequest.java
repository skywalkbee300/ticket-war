package com.ticketwar.notificationservice.notification.preference.dto;

import jakarta.validation.constraints.NotNull;
import java.time.OffsetDateTime;

public record NotificationPreferenceProjectionRequest(
    boolean emailEnabled,
    boolean smsEnabled,
    String phoneNumber,
    boolean paymentNotificationsEnabled,
    boolean refundNotificationsEnabled,
    boolean resaleOfferNotificationsEnabled,
    boolean gameChangeNotificationsEnabled,
    boolean inquiryNotificationsEnabled,
    @NotNull OffsetDateTime updatedAt) {}

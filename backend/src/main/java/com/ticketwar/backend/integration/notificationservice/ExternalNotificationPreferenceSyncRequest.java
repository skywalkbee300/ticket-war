package com.ticketwar.backend.integration.notificationservice;

import java.time.OffsetDateTime;

public record ExternalNotificationPreferenceSyncRequest(
    boolean emailEnabled,
    boolean smsEnabled,
    String phoneNumber,
    boolean paymentNotificationsEnabled,
    boolean refundNotificationsEnabled,
    boolean resaleOfferNotificationsEnabled,
    boolean gameChangeNotificationsEnabled,
    boolean inquiryNotificationsEnabled,
    OffsetDateTime updatedAt) {}

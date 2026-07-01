package com.ticketwar.backend.notification.preference.dto;

public record NotificationPreferenceResponseDto(
    boolean emailEnabled,
    boolean smsEnabled,
    String phoneNumber,
    boolean paymentNotificationsEnabled,
    boolean refundNotificationsEnabled,
    boolean resaleOfferNotificationsEnabled,
    boolean gameChangeNotificationsEnabled,
    boolean inquiryNotificationsEnabled) {}

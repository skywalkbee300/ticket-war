package com.ticketwar.backend.notification.preference.dto;

import jakarta.validation.constraints.Size;

public record NotificationPreferenceUpdateRequestDto(
    boolean emailEnabled,
    boolean smsEnabled,
    @Size(max = 30) String phoneNumber,
    boolean paymentNotificationsEnabled,
    boolean refundNotificationsEnabled,
    boolean resaleOfferNotificationsEnabled,
    boolean gameChangeNotificationsEnabled,
    boolean inquiryNotificationsEnabled) {}

package com.ticketwar.notificationservice.notification.preference.repository;

import com.ticketwar.notificationservice.notification.preference.entity.NotificationPreference;
import org.springframework.data.jpa.repository.JpaRepository;

public interface NotificationPreferenceRepository
    extends JpaRepository<NotificationPreference, Long> {}

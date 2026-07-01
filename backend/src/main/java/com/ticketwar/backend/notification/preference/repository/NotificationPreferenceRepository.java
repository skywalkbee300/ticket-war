package com.ticketwar.backend.notification.preference.repository;

import com.ticketwar.backend.notification.preference.entity.NotificationPreference;
import org.springframework.data.jpa.repository.JpaRepository;

public interface NotificationPreferenceRepository
    extends JpaRepository<NotificationPreference, Long> {}

package com.ticketwar.backend.notification.repository;

import com.ticketwar.backend.notification.entity.UserNotification;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UserNotificationRepository extends JpaRepository<UserNotification, Long> {

  boolean existsByDedupeKey(String dedupeKey);

  long countByUserIdAndReadFalse(Long userId);

  List<UserNotification> findByUserIdOrderByCreatedAtDescIdDesc(Long userId);

  List<UserNotification> findByUserIdAndReadFalse(Long userId);

  Optional<UserNotification> findByIdAndUserId(Long id, Long userId);
}

package com.ticketwar.backend.notification.repository;

import com.ticketwar.backend.notification.entity.NotificationEmailStatus;
import com.ticketwar.backend.notification.entity.NotificationSmsStatus;
import com.ticketwar.backend.notification.entity.UserNotification;
import jakarta.persistence.LockModeType;
import java.time.OffsetDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface UserNotificationRepository extends JpaRepository<UserNotification, Long> {

  boolean existsByDedupeKey(String dedupeKey);

  long countByUserIdAndReadFalse(Long userId);

  long countByEmailStatusIn(Collection<NotificationEmailStatus> statuses);

  long countBySmsStatusIn(Collection<NotificationSmsStatus> statuses);

  List<UserNotification> findByUserIdOrderByCreatedAtDescIdDesc(Long userId);

  List<UserNotification> findByUserIdAndReadFalse(Long userId);

  Optional<UserNotification> findByIdAndUserId(Long id, Long userId);

  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query(
      """
          select n
          from UserNotification n
          where n.id = :notificationId
          """)
  Optional<UserNotification> findByIdForEmailDelivery(@Param("notificationId") Long notificationId);

  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query(
      """
          select n
          from UserNotification n
          where n.id = :notificationId
          """)
  Optional<UserNotification> findByIdForSmsDelivery(@Param("notificationId") Long notificationId);

  @Query(
      """
          select n.id
          from UserNotification n
          where n.emailStatus in :statuses
            and (n.emailNextAttemptAt is null or n.emailNextAttemptAt <= :now)
          order by n.createdAt asc, n.id asc
          """)
  List<Long> findRetryableEmailIds(
      @Param("statuses") Collection<NotificationEmailStatus> statuses,
      @Param("now") OffsetDateTime now,
      Pageable pageable);

  @Query(
      """
          select n.id
          from UserNotification n
          where n.smsStatus in :statuses
            and (n.smsNextAttemptAt is null or n.smsNextAttemptAt <= :now)
          order by n.createdAt asc, n.id asc
          """)
  List<Long> findRetryableSmsIds(
      @Param("statuses") Collection<NotificationSmsStatus> statuses,
      @Param("now") OffsetDateTime now,
      Pageable pageable);

  @Query(
      """
          select n
          from UserNotification n
          where n.emailStatus in :statuses
          order by n.createdAt desc, n.id desc
          """)
  List<UserNotification> findByEmailStatuses(
      @Param("statuses") Collection<NotificationEmailStatus> statuses, Pageable pageable);

  @Query(
      """
          select n
          from UserNotification n
          where n.smsStatus in :statuses
          order by n.createdAt desc, n.id desc
          """)
  List<UserNotification> findBySmsStatuses(
      @Param("statuses") Collection<NotificationSmsStatus> statuses, Pageable pageable);
}

package com.ticketwar.notificationservice.user.repository;

import com.ticketwar.notificationservice.user.entity.UserAccount;
import java.time.OffsetDateTime;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface UserAccountRepository extends JpaRepository<UserAccount, Long> {

  @Modifying
  @Query(
      value =
          """
          INSERT INTO notification_user_contacts (id, email, phone_number, updated_at)
          VALUES (:userId, :email, :phoneNumber, :updatedAt)
          ON CONFLICT (id) DO UPDATE SET
            email = EXCLUDED.email,
            phone_number = EXCLUDED.phone_number,
            updated_at = EXCLUDED.updated_at
          WHERE notification_user_contacts.updated_at <= EXCLUDED.updated_at
          """,
      nativeQuery = true)
  int upsertIfNewer(
      @Param("userId") Long userId,
      @Param("email") String email,
      @Param("phoneNumber") String phoneNumber,
      @Param("updatedAt") OffsetDateTime updatedAt);
}

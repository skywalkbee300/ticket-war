package com.ticketwar.backend.user.repository;

import com.ticketwar.backend.global.security.Role;
import com.ticketwar.backend.user.entity.User;
import com.ticketwar.backend.user.entity.UserStatus;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface UserRepository extends JpaRepository<User, Long> {
  Optional<User> findByEmail(String email);

  boolean existsByEmail(String email);

  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query("select u from User u where u.id = :userId")
  Optional<User> findByIdForUpdate(@Param("userId") Long userId);

  @Query(
      """
      select u from User u
      where (:keyword is null or lower(u.email) like lower(concat('%', :keyword, '%'))
             or lower(coalesce(u.displayName, '')) like lower(concat('%', :keyword, '%')))
        and (:role is null or u.role = :role)
        and (:status is null or u.status = :status)
      order by u.id desc
      """)
  List<User> search(
      @Param("keyword") String keyword,
      @Param("role") Role role,
      @Param("status") UserStatus status);
}

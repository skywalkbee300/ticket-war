package com.ticketwar.backend.groupbooking.repository;

import com.ticketwar.backend.groupbooking.entity.GroupBookingRequest;
import com.ticketwar.backend.groupbooking.entity.GroupBookingRequestStatus;
import jakarta.persistence.LockModeType;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface GroupBookingRequestRepository extends JpaRepository<GroupBookingRequest, Long> {

  List<GroupBookingRequest> findByUserIdOrderByIdDesc(Long userId);

  Optional<GroupBookingRequest> findByIdAndUserId(Long id, Long userId);

  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query("select r from GroupBookingRequest r where r.id = :requestId")
  Optional<GroupBookingRequest> findByIdForUpdate(@Param("requestId") Long requestId);

  @Query(
      """
      select r
      from GroupBookingRequest r
      where (:gameId is null or r.game.id = :gameId)
        and (:status is null or r.status = :status)
        and (:userId is null or r.userId = :userId)
      order by r.id desc
      """)
  List<GroupBookingRequest> searchAdmin(
      @Param("gameId") Long gameId,
      @Param("status") GroupBookingRequestStatus status,
      @Param("userId") Long userId);

  @Query(
      """
      select r.id
      from GroupBookingRequest r
      where r.status = com.ticketwar.backend.groupbooking.entity.GroupBookingRequestStatus.ASSIGNED
        and r.expiresAt <= :now
      order by r.id asc
      """)
  List<Long> findExpiredAssignedRequestIds(@Param("now") OffsetDateTime now);
}

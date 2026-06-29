package com.ticketwar.backend.membership.repository;

import com.ticketwar.backend.membership.entity.MembershipSubscription;
import com.ticketwar.backend.membership.entity.MembershipSubscriptionStatus;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface MembershipSubscriptionRepository
    extends JpaRepository<MembershipSubscription, Long> {

  @Query(
      """
      select subscription from MembershipSubscription subscription
      join fetch subscription.plan plan
      where subscription.userId = :userId
        and subscription.status = :status
        and subscription.startsAt <= :now
        and subscription.endsAt > :now
      order by subscription.endsAt desc, subscription.id desc
      """)
  List<MembershipSubscription> findActiveByUserId(
      @Param("userId") Long userId,
      @Param("now") OffsetDateTime now,
      @Param("status") MembershipSubscriptionStatus status);

  @Query(
      """
      select subscription from MembershipSubscription subscription
      join fetch subscription.plan plan
      where subscription.userId = :userId
        and plan.code = :planCode
        and subscription.status = :status
        and subscription.startsAt <= :now
        and subscription.endsAt > :now
      """)
  Optional<MembershipSubscription> findActiveByUserIdAndPlanCode(
      @Param("userId") Long userId,
      @Param("planCode") String planCode,
      @Param("now") OffsetDateTime now,
      @Param("status") MembershipSubscriptionStatus status);
}

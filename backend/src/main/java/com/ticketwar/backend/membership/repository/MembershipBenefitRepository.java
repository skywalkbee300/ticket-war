package com.ticketwar.backend.membership.repository;

import com.ticketwar.backend.membership.entity.MembershipBenefit;
import com.ticketwar.backend.membership.entity.MembershipSubscriptionStatus;
import java.time.OffsetDateTime;
import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface MembershipBenefitRepository extends JpaRepository<MembershipBenefit, Long> {

  List<MembershipBenefit> findByPlanIdInAndActiveTrueOrderByIdAsc(Collection<Long> planIds);

  @Query(
      """
      select benefit from MembershipBenefit benefit
      join benefit.plan plan
      join MembershipSubscription subscription on subscription.plan = plan
      where subscription.userId = :userId
        and subscription.status = :status
        and subscription.startsAt <= :now
        and subscription.endsAt > :now
        and benefit.active = true
        and plan.active = true
      """)
  List<MembershipBenefit> findActiveBenefitsByUserId(
      @Param("userId") Long userId,
      @Param("now") OffsetDateTime now,
      @Param("status") MembershipSubscriptionStatus status);
}

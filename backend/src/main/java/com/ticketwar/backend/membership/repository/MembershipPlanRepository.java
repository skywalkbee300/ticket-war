package com.ticketwar.backend.membership.repository;

import com.ticketwar.backend.membership.entity.MembershipPlan;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MembershipPlanRepository extends JpaRepository<MembershipPlan, Long> {

  List<MembershipPlan> findByActiveTrueOrderByIdAsc();

  Optional<MembershipPlan> findByCodeAndActiveTrue(String code);
}

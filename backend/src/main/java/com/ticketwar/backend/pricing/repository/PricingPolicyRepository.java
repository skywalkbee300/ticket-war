package com.ticketwar.backend.pricing.repository;

import com.ticketwar.backend.pricing.entity.PricingPolicy;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PricingPolicyRepository extends JpaRepository<PricingPolicy, Long> {
  List<PricingPolicy> findByActiveTrue();

  List<PricingPolicy> findAllByOrderByPriorityDescIdDesc();
}

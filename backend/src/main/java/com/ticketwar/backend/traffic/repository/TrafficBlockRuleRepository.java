package com.ticketwar.backend.traffic.repository;

import com.ticketwar.backend.traffic.entity.TrafficBlockRule;
import com.ticketwar.backend.traffic.entity.TrafficBlockTargetType;
import java.time.OffsetDateTime;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface TrafficBlockRuleRepository extends JpaRepository<TrafficBlockRule, Long> {

  @Query(
      """
      select rule
      from TrafficBlockRule rule
      where rule.targetType = :targetType
        and rule.targetValue = :targetValue
        and rule.active = true
        and (rule.expiresAt is null or rule.expiresAt > :now)
      order by rule.id desc
      """)
  List<TrafficBlockRule> findEffectiveRules(
      @Param("targetType") TrafficBlockTargetType targetType,
      @Param("targetValue") String targetValue,
      @Param("now") OffsetDateTime now);

  List<TrafficBlockRule> findAllByOrderByCreatedAtDescIdDesc();
}
